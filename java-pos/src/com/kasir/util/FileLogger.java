package com.kasir.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;

public final class FileLogger {
    private static Path logPath = Path.of("logs", "kasir-activity.log");

    private FileLogger() {
    }

    public static void setLogPath(Path path) {
        logPath = path;
    }

    public static Path getLogPath() {
        return logPath;
    }

    public static void log(String level, String message) {
        try {
            Path parent = logPath.getParent();
            if (parent != null) Files.createDirectories(parent);
            String line = "[" + FormatUtil.formatWibDateTime(Instant.now()) + "] [" + level + "] "
                    + message + System.lineSeparator();
            Files.writeString(
                    logPath,
                    line,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException ex) {
            System.err.println("Gagal menulis log: " + ex.getMessage());
        }
    }

    public static List<String> readRecentLines(int maxLines) throws IOException {
        if (!Files.exists(logPath)) return List.of();
        List<String> all = Files.readAllLines(logPath, StandardCharsets.UTF_8);
        int from = Math.max(0, all.size() - maxLines);
        return all.subList(from, all.size());
    }
}
