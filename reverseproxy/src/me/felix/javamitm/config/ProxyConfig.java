package me.felix.javamitm.config;

import java.util.Locale;
import java.util.Set;

/**
 * me.felix.javamitm.config.ProxyConfig defines based on the CL flags, which hosts are allowed and which hosts are not allowed to intercept
 * @param allowed allowed domains to watch
 * @param disallowed explicit disallowed domains to watch
 */
public record ProxyConfig(Set<String> allowed, Set<String> disallowed) {

    public ProxyConfig {
        allowed = (allowed == null) ? Set.of() : Set.copyOf(allowed);
        disallowed = (disallowed == null) ? Set.of() : Set.copyOf(disallowed);
    }

    public boolean shouldIntercept(final String host) {
        final String normalized = host.toLowerCase(Locale.ROOT);

        if (matchesAny(normalized, disallowed))
            return false;

        if (allowed.isEmpty() || allowed.contains("*")) {
            return true;
        }

        return matchesAny(normalized, allowed);
    }

    private boolean matchesAny(final String host, final Set<String> patterns) {
        return patterns.stream().anyMatch(p -> host.equals(p) || host.endsWith("." + p));
    }
}
