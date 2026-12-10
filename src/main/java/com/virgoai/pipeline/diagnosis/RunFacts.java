package com.virgoai.pipeline.diagnosis;

import java.util.List;

/**
 * What the logs say happened in one run. A null value means the logs did not say,
 * so later steps must treat it as unknown and never guess.
 */
public record RunFacts(
        String runId,
        String job,
        String status,
        String extractMode,
        String writeMode,
        String startedAt,
        String endedAt,
        String failedStep,
        String error,
        Integer httpStatus,
        String sourceError,
        String sourceErrorDetail,
        Integer failedAttempts,
        Integer maxAttempts,
        Integer recordsRead,
        Integer recordsLoaded,
        Boolean watermarkMoved,
        String fromDate,
        String toDate,
        Integer startPage,
        Integer failedPage,
        Integer lastPageLoaded,
        Integer totalPages,
        Integer resumeFromPage,
        List<String> evidence) {
}
