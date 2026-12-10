package com.virgoai.pipeline.diagnosis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TicketBuilderTest {

    private static FixPlan plan() {
        Verdict v = new Verdict("r3", "institutions", Verdict.Decision.RESUME_FROM_PAGE, 38,
                "Confirm the source API is responding", false, "R6", "Records through page 37 already landed.",
                List.of("failedStep=EXTRACT", "writeMode=APPEND"));
        return new FixPlan("r3", "institutions", "partial-load-resume", v, "Load stopped partway: resume, don't rerun",
                "The institutions job stopped on page 38.",
                List.of("Do not rerun the job in full.", "Resume: `POST /jobs/institutions/run?fromPage=38`."),
                List.of("The resume run shows SUCCEEDED in `GET /runs`."),
                List.of("It times out again: escalate."),
                List.of("2026-12-10T20:58:02.503Z ERROR 33241 --- [pipeline] [exec-10] pipeline.job       : "
                        + "run_id=r3 job=institutions step=EXTRACT event=run_failed error=\"Read timed out\""));
    }

    @Test
    @SuppressWarnings("unchecked")
    void buildsAJiraV3CreateIssueBody() {
        Map<String, Object> body = TicketBuilder.build(plan(), "OPS", "Task");
        Map<String, Object> fields = (Map<String, Object>) body.get("fields");
        assertEquals(Map.of("key", "OPS"), fields.get("project"));
        assertEquals(Map.of("name", "Task"), fields.get("issuetype"));
        assertEquals("[virgoAI] institutions failed at EXTRACT: Load stopped partway: resume, don't rerun",
                fields.get("summary"));
        assertEquals(List.of("virgoai", "job-institutions", "verdict-resume-from-page"), fields.get("labels"));

        Map<String, Object> doc = (Map<String, Object>) fields.get("description");
        assertEquals("doc", doc.get("type"));
        assertEquals(1, doc.get("version"));
        String all = String.valueOf(doc);
        assertTrue(all.contains("type=orderedList"));
        assertTrue(all.contains("type=codeBlock"));
        assertTrue(all.contains("text=POST /jobs/institutions/run?fromPage=38, marks=[{type=code}]"));
        assertFalse(all.contains("`"));
        assertFalse(all.contains("pipeline.job       :"));
    }

    @Test
    void compactDropsTheLoggerPadding() {
        assertEquals("2026-12-10T20:58:02.503Z ERROR run_id=r3 job=institutions",
                TicketBuilder.compact("2026-12-10T20:58:02.503Z ERROR 33241 --- [pipeline] [exec] pipeline.job    : "
                        + "run_id=r3 job=institutions"));
    }

    @Test
    void inlineNeverProducesEmptyTextNodes() {
        assertEquals(1, TicketBuilder.inline("`only code`").size());
        assertEquals(1, TicketBuilder.inline("").size());
    }
}
