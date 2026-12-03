import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import me.felix.javamitm.StatusCode;
import me.felix.javamitm.config.ProxyConfig;
import me.felix.javamitm.config.ProxyConfigBuilder;
import me.felix.javamitm.executor.ConnectionHandler;
import me.felix.javamitm.logging.LoggingConfig;

import java.net.http.HttpClient;
import java.util.logging.Level;
import java.util.logging.Logger;

private static final Logger LOGGER = Logger.getLogger("me.felix.javamitm.Main");

private static final int PORT = 8080;

private static final String BASE_PATH = "/";

private static final String PROXY_TARGET_URL = "https://httpbin.org";

private static final HttpClient httpClient = HttpClient.newHttpClient();

private static ProxyConfig proxyConfig;

void main(String[] args) {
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

        final ConnectionHandler connectionHandler = new ConnectionHandler(proxyConfig, httpClient);

        httpContext.setHandler(exchange -> {
            final long startNanos = System.nanoTime();
            final String requestMethod = exchange.getRequestMethod();
            final String queryParameters = exchange.getRequestURI().toString();
            final String clientIp = exchange.getRemoteAddress().getAddress().getHostAddress();

            try (var outputStream = exchange.getResponseBody()) {
                var proxyRequest = connectionHandler.request(requestMethod, PROXY_TARGET_URL, queryParameters, exchange);
                var response = connectionHandler.response(proxyRequest, exchange);

                outputStream.write(response.body());

                final long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
                LOGGER.info(() -> "%s %s -> %d (%d ms) [%s]".formatted(
                        requestMethod, queryParameters, response.statusCode(), durationMs, clientIp
                ));
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Error handling %s %s from %s".formatted(requestMethod, queryParameters, clientIp), e);
                try {
                    exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.CODE, -1);
                } catch (IOException ignored) {
                    // Headers may already have been sent by ConnectionHandler
                }
            }
        });
        server.start();
        LOGGER.info(() -> "Proxy server started on port %d -> %s".formatted(PORT, PROXY_TARGET_URL));
}