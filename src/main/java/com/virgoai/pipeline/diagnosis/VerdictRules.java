package com.virgoai.pipeline.diagnosis;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.virgoai.pipeline.diagnosis.Verdict.Decision;

/**
 * Step 2 of the diagnosis: fixed rules that decide whether a failed run is safe to rerun.
 * No LLM is involved, so the same facts always give the same verdict.
 * Rules are checked in order; the first one that matches decides.
 */
@Component
public class VerdictRules {

    public Verdict decide(RunFacts f) {
        // R0: only failed runs get a verdict.
        if (!"FAILED".equals(f.status())) {
            return verdict(f, Decision.NOT_APPLICABLE, null, null, false, "R0",
                    "The run did not fail.", List.of("status=" + f.status()));
        }

        // R1: without the key facts, never guess.
        List<String> missing = new ArrayList<>();
        if (f.failedStep() == null) {
            missing.add("failedStep");
        }
        if (f.writeMode() == null) {
            missing.add("writeMode");
        }
        if (f.recordsLoaded() == null) {
            missing.add("recordsLoaded");
        }
        if ("INCREMENTAL".equals(f.extractMode()) && f.watermarkMoved() == null) {
            missing.add("watermarkMoved");
        }
        if (!missing.isEmpty()) {
            return verdict(f, Decision.UNKNOWN, null, null, true, "R1",
                    "The logs don't say " + String.join(", ", missing)
                            + ", so a safe rerun can't be confirmed.",
                    List.of("missing=" + String.join(",", missing)));
        }

        List<String> used = factsUsed(f);
        String prerequisite = prerequisite(f);

        // R2: a transform failure repeats on the same data.
        if ("TRANSFORM".equals(f.failedStep())) {
            return verdict(f, Decision.DO_NOT_RERUN, null, null, true, "R2",
                    "The transform failed on the data itself. A rerun reads the same data and fails "
                            + "the same way, so a developer has to fix the transform or the data first.",
                    used);
        }

        // R3: an incremental job whose watermark already moved would skip records.
        if ("INCREMENTAL".equals(f.extractMode()) && Boolean.TRUE.equals(f.watermarkMoved())) {
            return verdict(f, Decision.DO_NOT_RERUN, null, null, true, "R3",
                    "The watermark already moved past this window. A rerun would start from the new "
                            + "date and skip the records this run missed.",
                    used);
        }

        // R4: nothing landed, so a rerun cannot duplicate anything.
        if (f.recordsLoaded() == 0) {
            return verdict(f, Decision.SAFE_TO_RERUN, null, prerequisite, false, "R4",
                    "Nothing reached the target, so a rerun can't duplicate anything once the cause is fixed.",
                    used);
        }

        switch (f.writeMode()) {
            case "OVERWRITE":
                // R5: records landed, but a rerun replaces them by ID.
                return verdict(f, Decision.SAFE_TO_RERUN, null, prerequisite, false, "R5",
                        "Some records landed, but this job overwrites by ID, so a rerun replaces them "
                                + "instead of duplicating them.",
                        used);
            case "APPEND":
                if (f.resumeFromPage() != null) {
                    // R6: records landed, the job appends, and the logs give a resume point.
                    int lastLoaded = f.lastPageLoaded() != null ? f.lastPageLoaded() : f.resumeFromPage() - 1;
                    return verdict(f, Decision.RESUME_FROM_PAGE, f.resumeFromPage(), prerequisite, false, "R6",
                            "Records through page " + lastLoaded + " already landed and this job appends, "
                                    + "so a full rerun would duplicate them. Resuming from page "
                                    + f.resumeFromPage() + " loads only what's missing.",
                            used);
                }
                // R7: records landed, the job appends, and there is no resume point.
                return verdict(f, Decision.DO_NOT_RERUN, null, null, true, "R7",
                        "Records landed and this job appends, but the logs give no point to resume from. "
                                + "A rerun would duplicate them, so someone has to clean up or choose "
                                + "where to restart.",
                        used);
            default:
                return verdict(f, Decision.UNKNOWN, null, null, true, "R1",
                        "Unrecognised write mode " + f.writeMode() + ", so a safe rerun can't be confirmed.",
                        used);
        }
    }

    static String prerequisite(RunFacts f) {
        Integer http = f.httpStatus();
        if (http != null && (http == 401 || http == 403)) {
            return "Renew the source API credential";
        }
        String error = f.error() == null ? "" : f.error().toLowerCase(Locale.ROOT);
        if (error.contains("timed out") || error.contains("timeout") || error.contains("connection")) {
            return "Confirm the source API is responding";
        }
        return null;
    }

    private static List<String> factsUsed(RunFacts f) {
        List<String> used = new ArrayList<>();
        add(used, "failedStep", f.failedStep());
        add(used, "extractMode", f.extractMode());
        add(used, "writeMode", f.writeMode());
        add(used, "recordsLoaded", f.recordsLoaded());
        add(used, "watermarkMoved", f.watermarkMoved());
        add(used, "lastPageLoaded", f.lastPageLoaded());
        add(used, "resumeFromPage", f.resumeFromPage());
        add(used, "httpStatus", f.httpStatus());
        return List.copyOf(used);
    }

    private static void add(List<String> used, String name, Object value) {
        if (value != null) {
            used.add(name + "=" + value);
        }
    }

    private static Verdict verdict(RunFacts f, Decision decision, Integer resumeFromPage, String prerequisite,
            boolean escalate, String rule, String reason, List<String> factsUsed) {
        return new Verdict(f.runId(), f.job(), decision, resumeFromPage, prerequisite, escalate, rule, reason,
                factsUsed);
    }
}
