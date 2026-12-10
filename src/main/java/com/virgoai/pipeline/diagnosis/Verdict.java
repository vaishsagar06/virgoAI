package com.virgoai.pipeline.diagnosis;

import java.util.List;

/** Whether a failed run is safe to rerun, decided by fixed rules from its fact sheet. */
public record Verdict(
        String runId,
        String job,
        Decision decision,
        Integer resumeFromPage,
        String prerequisite,
        boolean escalate,
        String rule,
        String reason,
        List<String> factsUsed) {

    public enum Decision {
        SAFE_TO_RERUN,
        RESUME_FROM_PAGE,
        DO_NOT_RERUN,
        UNKNOWN,
        NOT_APPLICABLE
    }
}
