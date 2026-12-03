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

public class ConnectionHandler {

    //https://www.rfc-editor.org/info/rfc2616/#section-13.5.1
    private static final Set<String> SANITIZED = Set.of("connection", "keep-alive", "proxy-authenticate", "proxy-authorization", "te", "trailers", "transfer-encoding", "upgrade");

    //Crashes with these headers.
    private static final Set<String> RESTRICTED_HEADERS = Set.of("host", "connection", "content-length", "expect", "upgrade");

    private ProxyConfig proxyConfig;

    public ConnectionHandler(final ProxyConfig proxyConfig) {
        this.proxyConfig = proxyConfig;
    }

    public HttpRequest request(final String requestMethod, final String proxyTargetURl, final String queryParameters, final HttpExchange exchange) {
        final HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(proxyTargetURl + queryParameters))
                .method(requestMethod, HttpRequest.BodyPublishers.ofInputStream(exchange::getRequestBody));

        var requestHeaders = exchange.getRequestHeaders();

        requestHeaders.forEach((key, values) -> {
            if (!RESTRICTED_HEADERS.contains(key.toLowerCase(Locale.ROOT)))
                values.forEach(val -> requestBuilder.header(key, val));
        });

        requestBuilder.header("X-Forwarded-For", exchange.getRemoteAddress().getAddress().getHostAddress());

        return requestBuilder.build();
    }

    public HttpResponse<byte[]> response(final HttpClient httpClient, final HttpRequest proxyRequest, final HttpExchange exchange) {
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
            try {
                exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.CODE, -1);
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
            throw new RuntimeException(e);
        }
        return response;
    }


}
