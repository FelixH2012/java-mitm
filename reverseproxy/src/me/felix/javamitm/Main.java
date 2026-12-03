import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import me.felix.javamitm.StatusCode;
import me.felix.javamitm.config.ProxyConfig;
import me.felix.javamitm.config.ProxyConfigBuilder;
import me.felix.javamitm.executor.ConnectionHandler;

import java.net.http.HttpClient;
import java.util.logging.Level;
import java.util.logging.Logger;

private static final int PORT = 8080;

private static final String BASE_PATH = "/";

private static final String PROXY_TARGET_URL = "https://httpbin.org";

private static final HttpClient httpClient = HttpClient.newHttpClient();

public static final Logger LOGGER = Logger.getLogger("Java-mitm");

private static ProxyConfig proxyConfig;

void main(String[] args) {
    try {
        proxyConfig = ProxyConfigBuilder.getAccess().build(args);
        initializeHTTPServer();
    } catch (IOException e) {
        throw new RuntimeException(e);
    }
}

private static void initializeHTTPServer() throws IOException {

        final HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        final HttpContext httpContext = server.createContext(BASE_PATH);

        LOGGER.log(Level.INFO, "HTTP Server running.");

        final ConnectionHandler connectionHandler = new ConnectionHandler(proxyConfig);

        httpContext.setHandler(exchange -> {
            {
                try {
                    var outputStream = exchange.getResponseBody();

                    var queryParameters = exchange.getRequestURI().toString();

                    var requestMethod = exchange.getRequestMethod();

                    var proxyRequest = connectionHandler.request(requestMethod, PROXY_TARGET_URL, queryParameters, exchange);

                    var response = connectionHandler.response(httpClient, proxyRequest, exchange);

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