package com.virgoai.pipeline.diagnosis;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One pipeline log line, split into its key=value fields. */
public record LogEvent(String timestamp, String level, Map<String, String> fields, String raw) {

    private static final String LOGGER = "pipeline.job";
    private static final Pattern FIELD = Pattern.compile("(\\w+)=(\"([^\"]*)\"|\\S+)");

    public static Optional<LogEvent> parse(String line) {
        if (line == null) {
            return Optional.empty();
        }
        int logger = line.indexOf(LOGGER);
        int separator = logger < 0 ? -1 : line.indexOf(" : ", logger);
        if (separator < 0) {
            return Optional.empty();
        }
        String message = line.substring(separator + 3).trim();
        if (!message.startsWith("run_id=")) {
            return Optional.empty();
        }

        String[] head = line.trim().split("\\s+", 3);
        String timestamp = head.length > 0 ? head[0] : "";
        String level = head.length > 1 ? head[1] : "";

        Map<String, String> fields = new LinkedHashMap<>();
        Matcher matcher = FIELD.matcher(message);
        while (matcher.find()) {
            String quoted = matcher.group(3);
            fields.put(matcher.group(1), quoted != null ? quoted : matcher.group(2));
        }
        return Optional.of(new LogEvent(timestamp, level, fields, line.trim()));
    }

    public String get(String key) {
        return fields.get(key);
    }

    public String event() {
        return fields.getOrDefault("event", "");
    }
}
