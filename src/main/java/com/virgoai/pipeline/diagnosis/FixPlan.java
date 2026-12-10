package com.virgoai.pipeline.diagnosis;

import java.util.List;

/** Step 3 of the diagnosis: the runbook for a failed run, filled in with that run's facts. */
public record FixPlan(
        String runId,
        String job,
        String runbook,
        Verdict verdict,
        String title,
        String summary,
        List<String> steps,
        List<String> verify,
        List<String> escalateIf,
        List<String> evidence) {
}
