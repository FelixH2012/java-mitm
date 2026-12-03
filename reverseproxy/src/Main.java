import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import config.ProxyConfigBuilder;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.logging.Level;
import java.util.logging.Logger;

private static final int PORT = 8080;

private static final String BASE_PATH = "/";

private static final String PROXY_TARGET_URL = "https://httpbin.org";

private static final HttpClient httpClient = HttpClient.newHttpClient();

private static final Logger LOGGER = Logger.getLogger("Main");

//https://www.rfc-editor.org/info/rfc2616/#section-13.5.1
private static final Set<String> SANITIZED = Set.of("connection", "keep-alive", "proxy-authenticate", "proxy-authorization", "te", "trailers", "transfer-encoding", "upgrade");

//Crashes with these headers.
private static final Set<String> RESTRICTED_HEADERS = Set.of("host", "connection", "content-length", "expect", "upgrade");

void main(String[] args) {
    try {
        ProxyConfigBuilder.getAccess().buildConfig(args);
        initializeHTTPServer();
    } catch (IOException e) {
        throw new RuntimeException(e);
    }
}


private static void initializeHTTPServer() throws IOException {

        final HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        final HttpContext httpContext = server.createContext(BASE_PATH);

        LOGGER.log(Level.INFO, "HTTP Server running.");

        httpContext.setHandler(exchange -> {
            {
                try {
                    var outputStream = exchange.getResponseBody();

                    var queryParameters = exchange.getRequestURI().toString();

                    var requestMethod = exchange.getRequestMethod();

                    var requestHeaders = exchange.getRequestHeaders();

                    final HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                            .uri(URI.create(PROXY_TARGET_URL + queryParameters))
                            .method(requestMethod, HttpRequest.BodyPublishers.ofInputStream(exchange::getRequestBody));

                    requestHeaders.forEach((key, values) -> {
                        if (!RESTRICTED_HEADERS.contains(key.toLowerCase(Locale.ROOT)))
                            values.forEach(val -> requestBuilder.header(key, val));
                    });

                    requestBuilder.header("X-Forwarded-For", exchange.getRemoteAddress().getAddress().getHostAddress());

                    var proxyRequest = requestBuilder.build();

                    HttpResponse<byte[]> response = null;

                    try {
                        response = httpClient.send(proxyRequest, HttpResponse.BodyHandlers.ofByteArray());
                    } catch (InterruptedException e) {
                        LOGGER.log(Level.SEVERE, e.getMessage());
                        exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.CODE, -1);
                    }

                    assert response != null;
                    response.headers().map().forEach((key, value) -> value.forEach(headerValue -> {
                        if (!SANITIZED.contains(key.toLowerCase(Locale.ROOT)))
                            exchange.getResponseHeaders().add(key, headerValue);
                        else
                            LOGGER.log(Level.INFO, "Skipped " + key + " Header");
                    }));

                    exchange.sendResponseHeaders(response.statusCode(), response.body().length);
                    outputStream.write(response.body());

                    outputStream.close();
                } catch (Exception e) {
                    LOGGER.log(Level.SEVERE, e.getMessage());
                    exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.CODE, -1);
                }
            }
        });
        server.start();
}