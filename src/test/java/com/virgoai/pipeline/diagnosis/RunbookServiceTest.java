package com.virgoai.pipeline.diagnosis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class RunbookServiceTest {

    private final RunbookService service = new RunbookService(new VerdictRules());

    @Test
    void expiredCredentialGetsTheCredentialRunbook() {
        FixPlan plan = service.plan(new RunFacts("r1", "accounts", "FAILED", "FULL", "OVERWRITE", null, null,
                "EXTRACT", "401 Unauthorized", 401, "invalid_token", "access token expired", null, null, 0, 0,
                null, null, null, null, null, null, null, null, List.of())).orElseThrow();
        assertEquals("expired-credential", plan.runbook());
        assertTrue(plan.summary().contains("HTTP 401 (access token expired)"));
        assertTrue(plan.steps().get(1).contains("POST /jobs/accounts/run"));
        assertNoPlaceholders(plan);
    }

    @Test
    void transformErrorDropsTheSqlFromTheSummary() {
        FixPlan plan = service.plan(new RunFacts("r2", "transactions", "FAILED", "INCREMENTAL", "APPEND", null,
                null, "TRANSFORM", "Data conversion error converting 'USD 2.00'; SQL statement: INSERT INTO x",
                null, null, null, null, null, 1, 0, false, null, null, null, null, null, null, null, List.of()))
                .orElseThrow();
        assertEquals("transform-data-error", plan.runbook());
        assertTrue(plan.summary().contains("converting 'USD 2.00'."));
        assertFalse(plan.summary().contains("SQL statement"));
        assertTrue(plan.summary().contains("watermark did not move"));
        assertNoPlaceholders(plan);
    }

    @Test
    void partialLoadResumesFromTheRightPage() {
        FixPlan plan = service.plan(new RunFacts("r3", "institutions", "FAILED", "FULL", "APPEND", null, null,
                "EXTRACT", "I/O error on GET request for '/institutions': Read timed out", null, null, null, 3, 3,
                null, 3700, null, null, null, 1, 38, 37, 42, 38, List.of())).orElseThrow();
        assertEquals("partial-load-resume", plan.runbook());
        assertTrue(plan.summary().contains("page 38 of 42 after 3 attempts"));
        assertTrue(plan.steps().get(2).contains("POST /jobs/institutions/run?fromPage=38"));
        assertNoPlaceholders(plan);
    }

    @Test
    void unknownVerdictGetsTheGenericRunbook() {
        FixPlan plan = service.plan(new RunFacts("r4", "accounts", "FAILED", "FULL", null, null, null, "EXTRACT",
                "Boom", null, null, null, null, null, null, 0, null, null, null, null, null, null, null, null,
                List.of())).orElseThrow();
        assertEquals("generic-failure", plan.runbook());
        assertNoPlaceholders(plan);
    }

    @Test
    void successfulRunGetsNoPlan() {
        assertTrue(service.plan(new RunFacts("r5", "accounts", "SUCCEEDED", "FULL", "OVERWRITE", null, null, null,
                null, null, null, null, null, null, 1, 1, null, null, null, null, null, null, null, null, List.of()))
                .isEmpty());
    }

    private static void assertNoPlaceholders(FixPlan plan) {
        String all = plan.title() + plan.summary() + plan.steps() + plan.verify() + plan.escalateIf();
        assertFalse(all.contains("{{"), "unfilled placeholder in " + all);
    }
}
