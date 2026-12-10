package com.virgoai.pipeline.diagnosis;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns a fix plan into the body of a Jira "create issue" call (REST API v3).
 * The description is written in Atlassian Document Format, which v3 requires.
 */
public final class TicketBuilder {

    private TicketBuilder() {
    }

    public static Map<String, Object> build(FixPlan plan, String projectKey, String issueType) {
        Verdict v = plan.verdict();
        List<Object> content = new ArrayList<>();

        content.add(paragraph(inline(plan.summary())));

        content.add(heading("Verdict"));
        List<Object> verdictLine = new ArrayList<>();
        verdictLine.add(text(label(v.decision()), "strong"));
        if (v.resumeFromPage() != null) {
            verdictLine.add(text(" from page " + v.resumeFromPage(), "strong"));
        }
        verdictLine.add(text(" (rule " + v.rule() + "). " + v.reason()));
        content.add(paragraph(verdictLine));
        if (v.prerequisite() != null) {
            content.add(paragraph(List.of(text("Before rerunning: ", "strong"), text(v.prerequisite() + "."))));
        }
        if (v.escalate()) {
            content.add(paragraph(List.of(text("Escalation needed: ", "strong"),
                    text("support should not fix this alone."))));
        }

        content.add(heading("Fix steps"));
        content.add(list("orderedList", plan.steps()));
        content.add(heading("How to confirm the fix worked"));
        content.add(list("orderedList", plan.verify()));
        if (!plan.escalateIf().isEmpty()) {
            content.add(heading("Escalate if"));
            content.add(list("bulletList", plan.escalateIf()));
        }

        content.add(heading("Evidence from the logs"));
        List<String> lines = plan.evidence().stream().map(TicketBuilder::compact).toList();
        content.add(codeBlock(lines.isEmpty() ? "(no log lines found)" : String.join("\n", lines)));

        content.add(paragraph(List.of(text("Run " + plan.runId() + ". Written by virgoAI from the pipeline logs, "
                + "using the " + plan.runbook() + " runbook."))));

        Map<String, Object> description = new LinkedHashMap<>();
        description.put("type", "doc");
        description.put("version", 1);
        description.put("content", content);

        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("project", Map.of("key", projectKey));
        fields.put("issuetype", Map.of("name", issueType));
        fields.put("summary", summary(plan));
        fields.put("description", description);
        fields.put("labels", List.of("virgoai", "job-" + plan.job(),
                "verdict-" + v.decision().name().toLowerCase().replace('_', '-')));
        return Map.of("fields", fields);
    }

    static String summary(FixPlan plan) {
        String failedStep = plan.verdict().factsUsed().stream()
                .filter(f -> f.startsWith("failedStep="))
                .map(f -> f.substring("failedStep=".length()))
                .findFirst().orElse("unknown step");
        String s = "[virgoAI] " + plan.job() + " failed at " + failedStep + ": " + plan.title();
        return s.length() > 250 ? s.substring(0, 250) : s;
    }

    static String label(Verdict.Decision d) {
        return switch (d) {
            case SAFE_TO_RERUN -> "Safe to rerun";
            case RESUME_FROM_PAGE -> "Resume, don't rerun in full,";
            case DO_NOT_RERUN -> "Do not rerun";
            case UNKNOWN -> "Rerun safety unknown";
            case NOT_APPLICABLE -> "No action";
        };
    }

    /** A log line without the logger padding: timestamp, level and the key=value message. */
    static String compact(String line) {
        String[] head = line.trim().split("\\s+", 3);
        int sep = line.indexOf(" : ");
        String message = sep >= 0 ? line.substring(sep + 3).trim() : line.trim();
        String out = (head.length > 1 ? head[0] + " " + head[1] + " " : "") + message;
        return out.length() > 600 ? out.substring(0, 600) + "..." : out;
    }

    /** Splits `code` spans out of a line so Jira shows them in code style. */
    static List<Object> inline(String s) {
        List<Object> nodes = new ArrayList<>();
        String[] parts = s.split("`", -1);
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) {
                continue;
            }
            nodes.add(i % 2 == 1 ? text(parts[i], "code") : text(parts[i]));
        }
        if (nodes.isEmpty()) {
            nodes.add(text(" "));
        }
        return nodes;
    }

    private static Map<String, Object> text(String value, String... marks) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("type", "text");
        node.put("text", value);
        if (marks.length > 0) {
            List<Object> m = new ArrayList<>();
            for (String mark : marks) {
                m.add(Map.of("type", mark));
            }
            node.put("marks", m);
        }
        return node;
    }

    private static Map<String, Object> paragraph(List<Object> inline) {
        return Map.of("type", "paragraph", "content", inline);
    }

    private static Map<String, Object> heading(String value) {
        return Map.of("type", "heading", "attrs", Map.of("level", 3), "content", List.of(text(value)));
    }

    private static Map<String, Object> list(String type, List<String> items) {
        List<Object> listItems = new ArrayList<>();
        for (String item : items) {
            listItems.add(Map.of("type", "listItem", "content", List.of(paragraph(inline(item)))));
        }
        return Map.of("type", type, "content", listItems);
    }

    private static Map<String, Object> codeBlock(String value) {
        return Map.of("type", "codeBlock", "content", List.of(text(value)));
    }
}
