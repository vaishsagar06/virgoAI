package com.virgoai.pipeline.diagnosis;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One runbook: a title, a summary and three lists of steps, with {{placeholders}} for run facts. */
public record Runbook(String key, String title, String summary, List<String> steps, List<String> verify,
        List<String> escalateIf) {

    private static final Pattern ITEM = Pattern.compile("^(\\d+\\.|-)\\s+(.*)$");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    /** Reads src/main/resources/runbooks/{key}.md from the classpath. */
    public static Runbook load(String key) {
        String path = "runbooks/" + key + ".md";
        try (InputStream in = Runbook.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing runbook " + path);
            }
            return parse(key, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Runbook parse(String key, String markdown) {
        String title = key;
        StringBuilder summary = new StringBuilder();
        List<String> steps = new ArrayList<>();
        List<String> verify = new ArrayList<>();
        List<String> escalate = new ArrayList<>();
        String section = "";

        for (String raw : markdown.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("## ")) {
                section = line.substring(3).strip().toLowerCase();
                continue;
            }
            if (line.startsWith("# ")) {
                title = line.substring(2).strip();
                continue;
            }
            Matcher item = ITEM.matcher(line);
            String text = item.matches() ? item.group(2) : line;
            switch (section) {
                case "summary" -> summary.append(summary.isEmpty() ? "" : " ").append(line);
                case "fix steps" -> steps.add(text);
                case "verify" -> verify.add(text);
                case "escalate if" -> escalate.add(text);
                default -> {
                }
            }
        }
        return new Runbook(key, title, summary.toString(), List.copyOf(steps), List.copyOf(verify),
                List.copyOf(escalate));
    }

    /** A copy with every {{placeholder}} replaced; anything the facts don't give becomes "unknown". */
    public Runbook fill(Map<String, String> values) {
        return new Runbook(key, fill(title, values), fill(summary, values), fillAll(steps, values),
                fillAll(verify, values), fillAll(escalateIf, values));
    }

    private static List<String> fillAll(List<String> lines, Map<String, String> values) {
        return lines.stream().map(line -> fill(line, values)).toList();
    }

    private static String fill(String text, Map<String, String> values) {
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = values.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(value == null ? "unknown" : value));
        }
        m.appendTail(out);
        return out.toString();
    }
}
