package com.example.aiparamcad.pipeline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.aiparamcad.pipeline.PipelineState;

import java.util.*;

public class PipelineLogger {
    private static final Logger log = LoggerFactory.getLogger(PipelineLogger.class);
    private final List<Entry> entries = new ArrayList<>();
    private final long startTime = System.currentTimeMillis();

    public static class Entry {
        public PipelineState stage;
        public long timestamp;
        public String message;

        Entry(PipelineState stage, String message) {
            this.stage = stage;
            this.timestamp = System.currentTimeMillis();
            this.message = message;
        }
    }

    public void stageStart(PipelineState stage) {
        String msg = "[" + stage + "] starting...";
        log.info(msg);
        entries.add(new Entry(stage, msg));
    }

    public void stageEnd(PipelineState stage, String detail) {
        long elapsed = System.currentTimeMillis() - getLastTimestamp();
        String msg = "[" + stage + "] done in " + elapsed + "ms: " + detail;
        log.info(msg);
        entries.add(new Entry(stage, msg));
    }

    public void error(PipelineState stage, String error) {
        log.error("[{}] ERROR: {}", stage, error);
        entries.add(new Entry(stage, "ERROR: " + error));
    }

    public long totalElapsed() {
        return System.currentTimeMillis() - startTime;
    }

    public List<Entry> getEntries() { return entries; }

    private long getLastTimestamp() {
        return entries.isEmpty() ? startTime : entries.get(entries.size() - 1).timestamp;
    }

    public void printSummary() {
        System.out.println("\n=== Pipeline Log ===");
        for (Entry e : entries) {
            System.out.printf("[%s] %s%n", e.stage, e.message);
        }
        System.out.printf("Total: %dms%n", totalElapsed());
    }
}
