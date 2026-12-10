package com.virgoai.pipeline.diagnosis;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class FixPlanController {

    private final FactsService facts;
    private final RunbookService runbooks;

    public FixPlanController(FactsService facts, RunbookService runbooks) {
        this.facts = facts;
        this.runbooks = runbooks;
    }

    /** A fix plan for every failed run, most recent first. */
    @GetMapping("/plans")
    public List<FixPlan> plans() {
        return facts.failedRuns().stream().map(runbooks::plan).flatMap(Optional::stream).toList();
    }

    @GetMapping("/plans/{runId}")
    public FixPlan planForRun(@PathVariable("runId") String runId) {
        return facts.find(runId)
                .flatMap(runbooks::plan)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No failed run " + runId));
    }
}
