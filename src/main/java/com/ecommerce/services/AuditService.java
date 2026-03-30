package com.ecommerce.services;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Task 16: Audit Logging System
 * Immutable, timestamped logs of every system action.
 */
public class AuditService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private final List<String> logs = Collections.synchronizedList(new ArrayList<>());

    public void log(String actor, String message) {
        String timestamp = LocalDateTime.now().format(FMT);
        String entry = String.format("[%s] %s -> %s", timestamp, actor, message);
        logs.add(entry);
    }

    public List<String> getLogs() {
        return Collections.unmodifiableList(new ArrayList<>(logs));
    }

    public void printLogs() {
        List<String> snapshot = getLogs();
        if (snapshot.isEmpty()) {
            System.out.println("  (No audit logs yet)");
            return;
        }
        snapshot.forEach(entry -> System.out.println("  " + entry));
    }
}
