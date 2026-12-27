package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.dtos.LogFileResponse;
import io.github.akarshanreal.shawty.exceptions.LogFileNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogFileServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void readsTrailingLinesNewestFirstAndRejectsUnlistedFiles() throws IOException {
        Files.writeString(tempDir.resolve("shawty.log"), "line1\nline2\nline3\n", StandardCharsets.UTF_8);
        LogFileService service = new LogFileService(tempDir.toString());

        List<LogFileResponse> files = service.readRecent(2);
        assertEquals(3, files.size());
        assertEquals("shawty.log", files.get(0).name());
        assertTrue(files.get(0).exists());
        assertEquals(List.of("line2", "line3"), files.get(0).lines());
        assertFalse(files.get(1).exists());

        LogFileService.LogFileContent raw = service.readRaw("shawty.log");
        assertEquals("line1\nline2\nline3\n", new String(raw.content(), StandardCharsets.UTF_8));

        assertThrows(LogFileNotFoundException.class, () -> service.readRaw("../secret.txt"));
        assertThrows(LogFileNotFoundException.class, () -> service.readRaw("shawty.2.log"));
    }
}
