package com.virgoai.pipeline.diagnosis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.virgoai.pipeline.diagnosis.Verdict.Decision;

class VerdictRulesTest {

    private final VerdictRules rules = new VerdictRules();

    @Test
    void expiredCredentialIsSafeToRerunAfterRenewing() {
        Verdict v = rules.decide(failed("FULL", "OVERWRITE", "EXTRACT", "401 Unauthorized", 401, 0, null, null, null));
        assertEquals(Decision.SAFE_TO_RERUN, v.decision());
        assertEquals("R4", v.rule());
        assertEquals("Renew the source API credential", v.prerequisite());
        assertFalse(v.escalate());
    }

    @Test
    void transformFailureIsNotRerunAndEscalates() {
        Verdict v = rules.decide(failed("INCREMENTAL", "APPEND", "TRANSFORM",
                "Data conversion error converting 'USD 2.00'", null, 0, false, null, null));
        assertEquals(Decision.DO_NOT_RERUN, v.decision());
        assertEquals("R2", v.rule());
        assertTrue(v.escalate());
    }

    @Test
    void partialAppendWithResumePointResumes() {
        Verdict v = rules.decide(failed("FULL", "APPEND", "EXTRACT",
                "I/O error on GET request for '/institutions': Read timed out", null, 3700, null, 38, 37));
        assertEquals(Decision.RESUME_FROM_PAGE, v.decision());
        assertEquals(38, v.resumeFromPage());
        assertEquals("R6", v.rule());
        assertEquals("Confirm the source API is responding", v.prerequisite());
        assertTrue(v.reason().contains("page 37"));
    }

    @Test
    void movedWatermarkIsNotRerun() {
        Verdict v = rules.decide(failed("INCREMENTAL", "APPEND", "LOAD", "Write failed", null, 50, true, null, null));
        assertEquals(Decision.DO_NOT_RERUN, v.decision());
        assertEquals("R3", v.rule());
    }

    @Test
    void partialOverwriteIsSafeToRerun() {
        Verdict v = rules.decide(failed("FULL", "OVERWRITE", "LOAD", "Write failed", null, 500, null, null, null));
        assertEquals(Decision.SAFE_TO_RERUN, v.decision());
        assertEquals("R5", v.rule());
    }

    @Test
    void partialAppendWithoutResumePointIsNotRerun() {
        Verdict v = rules.decide(failed("FULL", "APPEND", "LOAD", "Write failed", null, 500, null, null, null));
        assertEquals(Decision.DO_NOT_RERUN, v.decision());
        assertEquals("R7", v.rule());
        assertTrue(v.escalate());
    }

    @Test
    void missingWriteModeIsUnknown() {
        Verdict v = rules.decide(failed("FULL", null, "EXTRACT", "Boom", null, 0, null, null, null));
        assertEquals(Decision.UNKNOWN, v.decision());
        assertEquals("R1", v.rule());
        assertTrue(v.escalate());
    }

    @Test
    void incrementalWithoutWatermarkFactIsUnknown() {
        Verdict v = rules.decide(failed("INCREMENTAL", "APPEND", "EXTRACT", "Boom", null, 0, null, null, null));
        assertEquals(Decision.UNKNOWN, v.decision());
        assertTrue(v.reason().contains("watermarkMoved"));
    }

    @Test
    void successfulRunGetsNoVerdict() {
        RunFacts ok = new RunFacts("run-1", "accounts", "SUCCEEDED", "FULL", "OVERWRITE", null, null, null, null,
                null, null, null, null, null, 1, 1, null, null, null, null, null, null, null, null, List.of());
        Verdict v = rules.decide(ok);
        assertEquals(Decision.NOT_APPLICABLE, v.decision());
        assertNull(v.prerequisite());
    }

    private static RunFacts failed(String extractMode, String writeMode, String failedStep, String error,
            Integer httpStatus, Integer recordsLoaded, Boolean watermarkMoved, Integer resumeFromPage,
            Integer lastPageLoaded) {
        return new RunFacts("run-1", "job", "FAILED", extractMode, writeMode, null, null, failedStep, error,
                httpStatus, null, null, null, null, null, recordsLoaded, watermarkMoved, null, null, null, null,
                lastPageLoaded, null, resumeFromPage, List.of());
    }
}
