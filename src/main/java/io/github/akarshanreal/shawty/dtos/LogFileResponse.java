package io.github.akarshanreal.shawty.dtos;

import java.time.Instant;
import java.util.List;

public record LogFileResponse(
        String name,
        boolean exists,
        long size,
        Instant lastModified,
        List<String> lines
) {
}
