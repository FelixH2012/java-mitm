package me.felix.javamitm.executor;

import com.sun.net.httpserver.HttpExchange;
import me.felix.javamitm.StatusCode;
import me.felix.javamitm.config.ProxyConfig;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ConnectionHandler {

    private static final Logger LOGGER = Logger.getLogger(ConnectionHandler.class.getName());

    //https://www.rfc-editor.org/info/rfc2616/#section-13.5.1
    private static final Set<String> SANITIZED = Set.of("connection", "keep-alive", "proxy-authenticate", "proxy-authorization", "te", "trailers", "transfer-encoding", "upgrade");

    //Crashes with these headers.
    private static final Set<String> RESTRICTED_HEADERS = Set.of("host", "connection", "content-length", "expect", "upgrade");

    private ProxyConfig proxyConfig;

    private final HttpClient httpClient;

    public ConnectionHandler(final ProxyConfig proxyConfig, final HttpClient httpClient) {
        this.proxyConfig = proxyConfig;
        this.httpClient = httpClient;
    }

    public HttpRequest request(final String requestMethod, final String proxyTargetURl, final String queryParameters, final HttpExchange exchange) {
        final HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(proxyTargetURl + queryParameters))
                .method(requestMethod, HttpRequest.BodyPublishers.ofInputStream(exchange::getRequestBody));

        var requestHeaders = exchange.getRequestHeaders();

        requestHeaders.forEach((key, values) -> {
            if (!RESTRICTED_HEADERS.contains(key.toLowerCase(Locale.ROOT))) {
                values.forEach(val -> requestBuilder.header(key, val));
            } else {
                LOGGER.fine(() -> "Stripped restricted request header: " + key);
            }
        });

        requestBuilder.header("X-Forwarded-For", exchange.getRemoteAddress().getAddress().getHostAddress());

        final HttpRequest request = requestBuilder.build();
        LOGGER.fine(() -> "Forwarding " + request.method() + " " + request.uri());
        return request;
    }

    public HttpResponse<byte[]> response(final HttpRequest proxyRequest, final HttpExchange exchange) {
        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(proxyRequest, HttpResponse.BodyHandlers.ofByteArray());
            assert response != null;
            response.headers().map().forEach((key, value) -> value.forEach(headerValue -> {
                if (!SANITIZED.contains(key.toLowerCase(Locale.ROOT)))
                    exchange.getResponseHeaders().add(key, headerValue);
            }));

            exchange.sendResponseHeaders(response.statusCode(), response.body().length);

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
        return response;
    }


}
