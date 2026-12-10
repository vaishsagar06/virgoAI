package com.virgoai.pipeline.diagnosis;

import java.util.Map;

/** What happened when virgoAI filed (or previewed) a ticket for one run. */
public record TicketRecord(
        String runId,
        String job,
        String status,
        String issueKey,
        String issueUrl,
        String error,
        String createdAt,
        Map<String, Object> payload) {
}
