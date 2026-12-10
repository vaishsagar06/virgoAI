package com.virgoai.pipeline.diagnosis;

import java.util.List;

/** Where log lines come from. Today a file; a Splunk search would be a second implementation. */
public interface LogSource {

    List<String> readLines();
}
