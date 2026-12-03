import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import com.sun.tools.javac.Main;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.logging.Level;
import java.util.logging.Logger;

private static final int PORT = 8080;

private static final String BASE_PATH = "/";

private static final String PROXY_TARGET_URL = "https://httpbin.org";

private static final HttpClient httpClient = HttpClient.newHttpClient();

private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

//https://www.rfc-editor.org/info/rfc2616/#section-13.5.1
private static final Set<String> sanitized = Set.of("connection", "keep-alive", "proxy-authenticate", "proxy-authorization", "te", "trailers", "transfer-encoding", "upgrade");

void main() {
    try {
        initializeHTTPServer();
    } catch (IOException e) {
        throw new RuntimeException(e);
    }
}


private static void initializeHTTPServer() throws IOException {

        final HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        final HttpContext httpContext = server.createContext(BASE_PATH);

        httpContext.setHandler(exchange -> {
            {

                LOGGER.log(Level.INFO, "HTTP Server running.");

                try {
                    final OutputStream outputStream = exchange.getResponseBody();

                    final String queryParameters = exchange.getRequestURI().toString();

                    final String requestMethod = exchange.getRequestMethod();

                    final Headers requestHeaders = exchange.getRequestHeaders();

                    //Create the HTTPRequest using the target proxy URL and the query parameter requested by the client.
                    var requestBuilder = HttpRequest.newBuilder().uri(URI.create(PROXY_TARGET_URL + queryParameters)).method(requestMethod, HttpRequest.BodyPublishers.ofInputStream(exchange::getRequestBody)).build();

                    HttpResponse<byte[]> response = null;

                    try {
                        response = httpClient.send(requestBuilder, HttpResponse.BodyHandlers.ofByteArray());
                    } catch (InterruptedException e) {
                        LOGGER.log(Level.SEVERE, e.getMessage());
                        exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.code, -1);
                    }

                    assert response != null;
                    response.headers().map().forEach((key, value) -> value.forEach(headerValue -> {
                        if (!sanitized.contains(key.toLowerCase(Locale.ROOT)))
                            exchange.getResponseHeaders().add(key, headerValue);
                        else
                            LOGGER.log(Level.INFO, "Skipped " + key + " Header");
                    }));

                    exchange.sendResponseHeaders(response.statusCode(), response.body().length);
                    outputStream.write(response.body());

                    outputStream.close();
                } catch (Exception e) {
                    LOGGER.log(Level.SEVERE, e.getMessage());
                    exchange.sendResponseHeaders(StatusCode.BAD_GATEWAY.code, -1);
                }
            }
        });
        server.start();
}