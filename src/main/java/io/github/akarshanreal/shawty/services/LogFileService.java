package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.dtos.LogFileResponse;
import io.github.akarshanreal.shawty.exceptions.LogFileNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads only the fixed application log files (never user-supplied paths).
 * Files are ordered newest-first: shawty.log, shawty.1.log, shawty.2.log.
 */
@Slf4j
@Service
public class LogFileService {

    private static final List<String> LOG_FILE_NAMES = List.of("shawty.log", "shawty.1.log", "shawty.2.log");

    private final Path logDirectory;

    public LogFileService(@Value("${app.logging.dir:logs}") String logDir) {
        this.logDirectory = Paths.get(logDir).toAbsolutePath().normalize();
    }

    public record LogFileContent(String name, Instant lastModified, byte[] content) {
    }

    public List<LogFileResponse> readRecent(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 5000));

        List<LogFileResponse> files = new ArrayList<>(LOG_FILE_NAMES.size());

        for (String name : LOG_FILE_NAMES) {
            files.add(readFile(name, safeLimit));
        }

        return files;
    }

    public LogFileContent readRaw(String name) {
        if (!LOG_FILE_NAMES.contains(name)) {
            throw new LogFileNotFoundException("Log file not found.");
        }
        Path path = logDirectory.resolve(name).normalize();
        if (!path.startsWith(logDirectory) || !Files.isRegularFile(path)) {
            throw new LogFileNotFoundException("Log file not found.");
        }
        try {
            byte[] content = Files.readAllBytes(path);
            Instant lastModified = Files.getLastModifiedTime(path).toInstant();
            return new LogFileContent(name, lastModified, content);
        } catch (IOException ex) {
            log.warn("event=log_file_read_failed file={} error={}", name, ex.toString());
            throw new LogFileNotFoundException("Log file not found.");
        }
    }

    private LogFileResponse readFile(String name, int limit) {
        Path path = logDirectory.resolve(name).normalize();
        if (!path.startsWith(logDirectory) || !Files.isRegularFile(path)) {
            return new LogFileResponse(name, false, 0L, null, List.of());
        }
        try {
            long size = Files.size(path);
            Instant lastModified = Files.getLastModifiedTime(path).toInstant();
            List<String> allLines = new ArrayList<>(Files.readAllLines(path, StandardCharsets.UTF_8));
            int fromIndex = Math.max(0, allLines.size() - limit);
            List<String> lines = allLines.subList(fromIndex, allLines.size());
            return new LogFileResponse(name, true, size, lastModified, List.copyOf(lines));
        } catch (IOException ex) {
            log.warn("event=log_file_read_failed file={} error={}", name, ex.toString());
            return new LogFileResponse(name, false, 0L, null, List.of());
        }
    }
}
