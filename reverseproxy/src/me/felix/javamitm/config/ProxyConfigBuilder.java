package me.felix.javamitm.config;

import me.felix.javamitm.model.Host;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class ProxyConfigBuilder {

    private static final ProxyConfigBuilder access = new ProxyConfigBuilder();

    //Initialize as null so we can access the functions from proxyConfig.
    private ProxyConfig proxyConfig = new ProxyConfig(Set.of(), Set.of());

    public ProxyConfig build(final String[] args) {
        final Set<String> allowed = new HashSet<>();
        final Set<String> disallowed = new HashSet<>();

        for (int i = 0; i < args.length; i++) {
            final String flag = args[i].toLowerCase(Locale.ROOT);

            if ("--allowed".equals(flag) || "--disallowed".equals(flag)) {
                if (i + 1 >= args.length)
                    throw new IllegalArgumentException("Missing value for flag: " + args[i]);

                final String[] rawHosts = args[++i].split(",");
                final Set<String> targetSet = "--allowed".equals(flag) ? allowed : disallowed;

                for (final String rawHost : rawHosts) {
                    final Host host = new Host(rawHost);
                    if (!host.value().isEmpty())
                        targetSet.add(host.value());

                }
            } else {
                throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        return new ProxyConfig(allowed, disallowed);
    }

    public static ProxyConfigBuilder getAccess() {
        return access;
    }

    public ProxyConfig getProxyConfig() {
        return proxyConfig;
    }
}
