package com.virgoai.pipeline.diagnosis;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class FactsController {

    private final FactsService facts;

    public FactsController(FactsService facts) {
        this.facts = facts;
    }

    /** Failed runs by default; add ?status=all to see every run. */
    @GetMapping("/facts")
    public List<RunFacts> facts(@RequestParam(name = "status", defaultValue = "failed") String status) {
        return "all".equalsIgnoreCase(status) ? facts.allRuns() : facts.failedRuns();
    }

    @GetMapping("/facts/{runId}")
    public RunFacts factsForRun(@PathVariable("runId") String runId) {
        return facts.find(runId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No run " + runId));
    }
}
