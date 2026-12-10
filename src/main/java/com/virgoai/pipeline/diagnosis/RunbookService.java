package com.virgoai.pipeline.diagnosis;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.virgoai.pipeline.diagnosis.Verdict.Decision;

/** Picks the runbook for a failed run and fills it in. No LLM: this is also the fallback ticket. */
@Component
public class RunbookService {

    static final List<String> KEYS =
            List.of("expired-credential", "transform-data-error", "partial-load-resume", "generic-failure");

    private final Map<String, Runbook> library = new HashMap<>();
    private final VerdictRules rules;

    public RunbookService(VerdictRules rules) {
        this.rules = rules;
        for (String key : KEYS) {
            library.put(key, Runbook.load(key));
        }
    }

    public Optional<FixPlan> plan(RunFacts facts) {
        Verdict verdict = rules.decide(facts);
        if (verdict.decision() == Decision.NOT_APPLICABLE) {
            return Optional.empty();
        }
        String key = select(facts, verdict);
        Runbook filled = library.get(key).fill(values(facts, verdict));
        return Optional.of(new FixPlan(facts.runId(), facts.job(), key, verdict, filled.title(), filled.summary(),
                filled.steps(), filled.verify(), filled.escalateIf(), facts.evidence()));
    }

    static String select(RunFacts f, Verdict v) {
        if (v.decision() == Decision.UNKNOWN) {
            return "generic-failure";
        }
        Integer http = f.httpStatus();
        if (http != null && (http == 401 || http == 403)) {
            return "expired-credential";
        }
        if ("TRANSFORM".equals(f.failedStep())) {
            return "transform-data-error";
        }
        if (v.decision() == Decision.RESUME_FROM_PAGE) {
            return "partial-load-resume";
        }
        return "generic-failure";
    }

    static Map<String, String> values(RunFacts f, Verdict v) {
        Map<String, String> values = new HashMap<>();
        put(values, "runId", f.runId());
        put(values, "job", f.job());
        put(values, "failedStep", f.failedStep());
        put(values, "httpStatus", f.httpStatus());
        put(values, "sourceErrorDetail", f.sourceErrorDetail());
        put(values, "recordsLoaded", f.recordsLoaded());
        put(values, "failedPage", f.failedPage());
        put(values, "totalPages", f.totalPages());
        put(values, "failedAttempts", f.failedAttempts());
        put(values, "lastPageLoaded", f.lastPageLoaded());
        put(values, "resumeFromPage", f.resumeFromPage());
        put(values, "verdictReason", v.reason());
        put(values, "errorShort", shorten(f.error()));
        values.put("watermarkNote", Boolean.FALSE.equals(f.watermarkMoved())
                ? " and the watermark did not move, so no records will be skipped later" : "");
        return values;
    }

    /** The error without the SQL statement H2 appends to it. */
    static String shorten(String error) {
        if (error == null) {
            return null;
        }
        int sql = error.indexOf("; SQL statement");
        String head = sql >= 0 ? error.substring(0, sql) : error;
        return head.length() > 200 ? head.substring(0, 200) + "..." : head;
    }

    private static void put(Map<String, String> values, String key, Object value) {
        if (value != null) {
            values.put(key, String.valueOf(value));
        }
    }
}
