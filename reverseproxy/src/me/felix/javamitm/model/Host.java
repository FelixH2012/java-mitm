package me.felix.javamitm.model;

import java.net.URI;
import java.util.Locale;

public record Host(String value) {
    public Host {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException("Host cant be empty");

        value = normalize(value);
    }

    private static String normalize(final String raw) {
        final String trimmed = raw.trim().toLowerCase(Locale.ROOT);

        if ("*".equals(trimmed))
            return "*";

        final String withScheme = trimmed.contains("://") ? trimmed : "http://" + trimmed;
        final String host = URI.create(withScheme).getHost();

        if (host == null || host.isBlank())
            throw new IllegalArgumentException("Could not parse host from: " + raw);

        return host;
    }
}