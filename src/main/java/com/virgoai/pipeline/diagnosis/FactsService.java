package com.virgoai.pipeline.diagnosis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

/** Step 1 of the diagnosis: turn raw log lines into one fact sheet per run. */
@Component
public class FactsService {

    private final LogSource logs;

    public FactsService(LogSource logs) {
        this.logs = logs;
    }

    /** Every run found in the logs, most recent first. */
    public List<RunFacts> allRuns() {
        Map<String, List<LogEvent>> byRun = new LinkedHashMap<>();
        for (String line : logs.readLines()) {
            LogEvent.parse(line).ifPresent(event ->
                    byRun.computeIfAbsent(event.get("run_id"), id -> new ArrayList<>()).add(event));
        }
        List<RunFacts> runs = new ArrayList<>();
        for (Map.Entry<String, List<LogEvent>> entry : byRun.entrySet()) {
            runs.add(build(entry.getKey(), entry.getValue()));
        }
        Collections.reverse(runs);
        return runs;
    }

    public List<RunFacts> failedRuns() {
        return allRuns().stream().filter(run -> "FAILED".equals(run.status())).toList();
    }

    public Optional<RunFacts> find(String runId) {
        return allRuns().stream().filter(run -> run.runId().equals(runId)).findFirst();
    }

    static RunFacts build(String runId, List<LogEvent> events) {
        Map<String, String> latest = new LinkedHashMap<>();
        String status = "RUNNING";
        String startedAt = null;
        String endedAt = null;
        String failedStep = null;
        String error = null;
        Integer lastPageDone = null;
        int failedAttempts = 0;
        List<String> evidence = new ArrayList<>();
        String lastPageDoneLine = null;

        for (LogEvent event : events) {
            latest.putAll(event.fields());
            switch (event.event()) {
                case "run_started" -> startedAt = event.timestamp();
                case "page_done" -> {
                    lastPageDone = toInt(event.get("page"));
                    lastPageDoneLine = event.raw();
                }
                case "page_attempt_failed" -> failedAttempts++;
                case "run_failed" -> {
                    status = "FAILED";
                    failedStep = event.get("step");
                    error = event.get("error");
                    endedAt = event.timestamp();
                }
                case "run_succeeded" -> {
                    status = "SUCCEEDED";
                    endedAt = event.timestamp();
                }
                default -> {
                }
            }
            if (!"page_done".equals(event.event())) {
                if (lastPageDoneLine != null) {
                    evidence.add(lastPageDoneLine);
                    lastPageDoneLine = null;
                }
                evidence.add(event.raw());
            }
        }
        if (lastPageDoneLine != null) {
            evidence.add(lastPageDoneLine);
        }

        Integer lastPageLoaded = toInt(latest.get("last_page_loaded"));
        if (lastPageLoaded == null) {
            lastPageLoaded = lastPageDone;
        }
        Integer recordsLoaded = toInt(latest.get("records_loaded"));
        if (recordsLoaded == null) {
            recordsLoaded = toInt(latest.get("records_loaded_total"));
        }

        return new RunFacts(
                runId,
                latest.get("job"),
                status,
                latest.get("extract_mode"),
                latest.get("write_mode"),
                startedAt,
                endedAt,
                failedStep,
                error,
                toInt(latest.get("http_status")),
                latest.get("response_error"),
                latest.get("response_detail"),
                failedAttempts == 0 ? null : failedAttempts,
                toInt(latest.get("max_attempts")),
                toInt(latest.get("records_read")),
                recordsLoaded,
                toBoolean(latest.get("watermark_moved")),
                latest.get("from_date"),
                latest.get("to_date"),
                toInt(latest.get("start_page")),
                toInt(latest.get("failed_page")),
                lastPageLoaded,
                toInt(latest.get("total_pages")),
                toInt(latest.get("resume_from_page")),
                List.copyOf(evidence));
    }

    private static Integer toInt(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Boolean toBoolean(String value) {
        return value == null ? null : Boolean.valueOf(value);
    }
}
