package config;

import java.util.Set;

public class ProxyConfigBuilder {

    private static final ProxyConfigBuilder access = new ProxyConfigBuilder();

    //Initialize as null so we can access the functions from proxyConfig.
    private ProxyConfig proxyConfig = new ProxyConfig(Set.of(), Set.of());

    public void buildConfig(final String[] args) {
        for (int i = 0; i < args.length; i ++) {
        }
    }

    public static ProxyConfigBuilder getAccess() {
        return access;
    }

    public ProxyConfig getProxyConfig() {
        return proxyConfig;
    }
}
