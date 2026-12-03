package me.felix.javamitm.inspector;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record InterceptedResponse(
        Instant timestamp,
        int statusCode,
        Map<String, List<String>> headers,
        byte[] body
) {}