package me.felix.javamitm.inspector;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record InterceptedRequest(
        long id,
        Instant timestamp,
        String method,
        URI uri,
        Map<String, List<String>> headers,
        byte[] body
) {}