package me.felix.javamitm.executor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import me.felix.javamitm.inspector.ConsoleTrafficInspector;
import me.felix.javamitm.inspector.InterceptedRequest;
import me.felix.javamitm.inspector.InterceptedResponse;
import me.felix.javamitm.model.StatusCode;
import me.felix.javamitm.config.ProxyConfig;
import me.felix.javamitm.model.Host;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ConnectionHandler implements HttpHandler {

    private static final Logger LOGGER = Logger.getLogger(ConnectionHandler.class.getName());

    //https://www.rfc-editor.org/info/rfc2616/#section-13.5.1
    private static final Set<String> SANITIZED = Set.of("connection", "keep-alive", "proxy-authenticate", "proxy-authorization", "te", "trailers", "transfer-encoding", "upgrade");

    //Crashes with these headers.
    private static final Set<String> RESTRICTED_HEADERS = Set.of("host", "connection", "content-length", "expect", "upgrade");

    private final ProxyConfig proxyConfig;

    private final HttpClient httpClient;

    public ConnectionHandler(final ProxyConfig proxyConfig, final HttpClient httpClient) {
        this.proxyConfig = proxyConfig;
        this.httpClient = httpClient;
    }

    public HttpRequest request(final URI proxyTargetUrl, final HttpExchange exchange, final byte[] requestBody) {
        final HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(proxyTargetUrl)
                .method(exchange.getRequestMethod(), HttpRequest.BodyPublishers.ofByteArray(requestBody));

        exchange.getRequestHeaders().forEach((key, values) -> {
            if (!RESTRICTED_HEADERS.contains(key.toLowerCase(Locale.ROOT))) {
                values.forEach(val -> requestBuilder.header(key, val));
            } else {
                LOGGER.fine(() -> "Stripped restricted request header: " + key);
            }
        });

        final HttpRequest request = requestBuilder.build();
        LOGGER.fine(() -> "Forwarding " + request.method() + " " + request.uri());
        return request;
    }

    public void response(final HttpRequest proxyRequest, final HttpExchange exchange) {
        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(proxyRequest, HttpResponse.BodyHandlers.ofByteArray());
            assert response != null;
            response.headers().map().forEach((key, value) -> value.forEach(headerValue -> {
                if (!SANITIZED.contains(key.toLowerCase(Locale.ROOT)))
                    exchange.getResponseHeaders().add(key, headerValue);
            }));

            final byte[] body = response.body();
            exchange.sendResponseHeaders(response.statusCode(), body.length == 0 ? -1 : body.length);
            if (body.length > 0) {
                try (var outputStream = exchange.getResponseBody()) {
                    outputStream.write(body);
                }
            }

        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.log(Level.SEVERE, "Upstream request failed for " + proxyRequest.uri(), e);
            try {
                exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.CODE, -1);
            } catch (IOException ex) {
                LOGGER.log(Level.WARNING, "Failed to send 502 Bad Gateway response", ex);
                throw new RuntimeException(ex);
            }
            throw new RuntimeException(e);
        }
    }

    private URI resolveTargetUri(final HttpExchange exchange) {
        final URI rawUri = exchange.getRequestURI();

        if (rawUri.isAbsolute())
            return rawUri;

        final String hostHeader = exchange.getRequestHeaders().getFirst("Host");

        if (hostHeader == null || hostHeader.isBlank())
            throw new IllegalArgumentException("No host header in an absolute URI request.");

        return URI.create("http://" + hostHeader + rawUri);
    }

    @Override
    public void handle(final HttpExchange exchange) throws IOException {
        try {
            final URI targetUri = resolveTargetUri(exchange);
            final Host targetHost = new Host(targetUri.getHost());

            final byte[] requestBody = exchange.getRequestBody().readAllBytes();

            final boolean shouldInspect = proxyConfig.shouldIntercept(targetHost.value());

            InterceptedRequest interceptedRequest = null;

            final AtomicInteger requestCounter = new AtomicInteger(0);

            final ConsoleTrafficInspector trafficInspector = new ConsoleTrafficInspector();

            if (shouldInspect) {
                interceptedRequest = new InterceptedRequest(
                        requestCounter.incrementAndGet(),
                        Instant.now(),
                        exchange.getRequestMethod(),
                        targetUri,
                        exchange.getRequestHeaders(),
                        requestBody
                );
                trafficInspector.onRequest(interceptedRequest);
            }

            final HttpRequest proxyRequest = request(targetUri, exchange, requestBody);
            final HttpResponse<byte[]> response = httpClient.send(proxyRequest, HttpResponse.BodyHandlers.ofByteArray());

            if (shouldInspect) {
                final var interceptedRes = new InterceptedResponse(
                        Instant.now(),
                        response.statusCode(),
                        response.headers().map(),
                        response.body()
                );
                trafficInspector.onResponse(interceptedRequest, interceptedRes);
            }

        } catch (Exception e) {
            exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.CODE, -1);
        } finally {
            exchange.close();
        }
    }
}
