package me.felix.javamitm;

import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import me.felix.javamitm.config.ProxyConfig;
import me.felix.javamitm.config.ProxyConfigBuilder;
import me.felix.javamitm.executor.ConnectionHandler;
import me.felix.javamitm.logging.LoggingConfig;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Main {

    private static final Logger LOGGER = Logger.getLogger("me.felix.javamitm.Main");

    private static final int PORT = 8080;

    private static final String BASE_PATH = "/";

    private static final HttpClient httpClient = HttpClient.newHttpClient();

    private static ProxyConfig proxyConfig;

    public static void main(String[] args) {
        LoggingConfig.configure(Level.INFO);
        try {
            proxyConfig = ProxyConfigBuilder.getAccess().build(args);
            initializeHTTPServer();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to start HTTP server", e);
            throw new RuntimeException(e);
        }
    }

    private static void initializeHTTPServer() throws IOException {

        final HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        final HttpContext httpContext = server.createContext(BASE_PATH);

        httpContext.setHandler(new ConnectionHandler(proxyConfig, httpClient));
        server.start();
        LOGGER.info(() -> "Proxy server started on port " + PORT);
    }
}
