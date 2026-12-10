package com.virgoai.pipeline.diagnosis;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class VerdictController {

    private final FactsService facts;
    private final VerdictRules rules;

    public VerdictController(FactsService facts, VerdictRules rules) {
        this.facts = facts;
        this.rules = rules;
    }

    /** A verdict for every failed run, most recent first. */
    @GetMapping("/verdicts")
    public List<Verdict> verdicts() {
        return facts.failedRuns().stream().map(rules::decide).toList();
    }

    @GetMapping("/verdicts/{runId}")
    public Verdict verdictForRun(@PathVariable("runId") String runId) {
        return facts.find(runId)
                .map(rules::decide)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No run " + runId));
    }
}
