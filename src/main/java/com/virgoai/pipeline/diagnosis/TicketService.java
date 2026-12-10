package com.virgoai.pipeline.diagnosis;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

/**
 * Step 4 of the diagnosis: files one Jira ticket per failed run.
 * In dry-run mode it builds the exact request and keeps it for you to inspect, without calling Jira.
 */
@Component
public class TicketService {

    private final FactsService facts;
    private final RunbookService runbooks;
    private final JiraClient jira;
    private final boolean dryRun;
    private final String projectKey;
    private final String issueType;
    private final Map<String, TicketRecord> byRun = new LinkedHashMap<>();

    public TicketService(FactsService facts, RunbookService runbooks, JiraClient jira,
            @Value("${jira.dry-run:true}") boolean dryRun,
            @Value("${jira.project-key:OPS}") String projectKey,
            @Value("${jira.issue-type:Task}") String issueType) {
        this.facts = facts;
        this.runbooks = runbooks;
        this.jira = jira;
        this.dryRun = dryRun;
        this.projectKey = projectKey;
        this.issueType = issueType;
    }

    /** Files a ticket for one failed run. A run that already has a real ticket keeps it. */
    public synchronized Optional<TicketRecord> fileFor(String runId) {
        TicketRecord existing = byRun.get(runId);
        if (existing != null && "CREATED".equals(existing.status())) {
            return Optional.of(existing);
        }
        Optional<FixPlan> plan = facts.find(runId).flatMap(runbooks::plan);
        if (plan.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> payload = TicketBuilder.build(plan.get(), projectKey, issueType);
        TicketRecord record;
        if (dryRun) {
            record = record(plan.get(), "DRY_RUN", null, null, payload);
        } else {
            try {
                String key = jira.createIssue(payload);
                record = record(plan.get(), "CREATED", key, null, payload);
            } catch (RestClientResponseException e) {
                record = record(plan.get(), "FAILED", null,
                        "Jira answered " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString(), payload);
            } catch (RuntimeException e) {
                record = record(plan.get(), "FAILED", null, e.getMessage(), payload);
            }
        }
        byRun.put(runId, record);
        return Optional.of(record);
    }

    public List<TicketRecord> fileForAllFailed() {
        List<TicketRecord> out = new ArrayList<>();
        for (RunFacts run : facts.failedRuns()) {
            fileFor(run.runId()).ifPresent(out::add);
        }
        return out;
    }

    public synchronized List<TicketRecord> all() {
        List<TicketRecord> out = new ArrayList<>(byRun.values());
        java.util.Collections.reverse(out);
        return out;
    }

    public boolean dryRun() {
        return dryRun;
    }

    private TicketRecord record(FixPlan plan, String status, String key, String error, Map<String, Object> payload) {
        return new TicketRecord(plan.runId(), plan.job(), status, key, key == null ? null : jira.browseUrl(key),
                error, Instant.now().toString(), payload);
    }
}
