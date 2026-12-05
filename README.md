# Java-mitm

Small java project to improve myself in the underhood of an reverse proxy & the working of mitm.

## Class Diagram

<!-- CLASS_DIAGRAM_START -->
```mermaid
classDiagram
    class ConnectionHandler {
        -Logger LOGGER$
        -Set~String~ SANITIZED$
        -Set~String~ RESTRICTED_HEADERS$
        -ProxyConfig proxyConfig
        -HttpClient httpClient
        +ConnectionHandler(ProxyConfig proxyConfig, HttpClient httpClient) public
        +request(URI proxyTargetUrl, HttpExchange exchange, byte[] requestBody) HttpRequest
        +response(HttpRequest proxyRequest, HttpExchange exchange) void
        -resolveTargetUri(HttpExchange exchange) URI
        +handle(HttpExchange exchange) void
    }
    class ConsoleTrafficInspector {
        +onRequest(InterceptedRequest request) void
        +onResponse(InterceptedRequest request, InterceptedResponse response) void
    }
    class Host {
        <<record>>
        +String value
        -normalize(String raw) String$
    }
    class InterceptedRequest {
        <<record>>
        +long id
        +Instant timestamp
        +String method
        +URI uri
        +List~String~~ headers
        +byte[] body
    }
    class InterceptedResponse {
        <<record>>
        +Instant timestamp
        +int statusCode
        +List~String~~ headers
        +byte[] body
    }
    class LoggingConfig {
        -String BASE_LOGGER_NAME$
        -String LOG_FORMAT$
        +LoggingConfig() private
        +configure(Level level) void$
        -createConsoleHandler(Level level, Formatter formatter) Handler$
    }
    class Main {
        -Logger LOGGER$
        -int PORT$
        -String BASE_PATH$
        -HttpClient httpClient$
        -ProxyConfig proxyConfig$
        +main(String[] args) void$
        -initializeHTTPServer() void$
    }
    class ProxyConfig {
        <<record>>
        +Set~String~ allowed
        +Set~String~ disallowed
        +shouldIntercept(String host) boolean
        -matchesAny(String host, Set~String~ patterns) boolean
    }
    class ProxyConfigBuilder {
        -ProxyConfigBuilder access$
        -ProxyConfig proxyConfig
        +build(String[] args) ProxyConfig
        +getAccess() ProxyConfigBuilder$
        +getProxyConfig() ProxyConfig
    }
    class SanitizedRequest {
    }
    class StatusCode {
        <<enumeration>>
        BAD_GATEWAY
        +int CODE
        +String NAME
    }
    class TrafficInspector {
        <<interface>>
        +onRequest(InterceptedRequest request) void
        +onResponse(InterceptedRequest request, InterceptedResponse response) void
    }
    ConnectionHandler ..> ConsoleTrafficInspector
    ConnectionHandler ..> Host
    ConnectionHandler ..> InterceptedRequest
    ConnectionHandler ..> InterceptedResponse
    ConnectionHandler ..> ProxyConfig
    ConnectionHandler ..> StatusCode
    ConsoleTrafficInspector ..> InterceptedRequest
    ConsoleTrafficInspector ..> InterceptedResponse
    HttpHandler <|.. ConnectionHandler
    Main ..> ConnectionHandler
    Main ..> LoggingConfig
    Main ..> ProxyConfig
    Main ..> ProxyConfigBuilder
    ProxyConfigBuilder ..> Host
    ProxyConfigBuilder ..> ProxyConfig
    TrafficInspector ..> InterceptedRequest
    TrafficInspector ..> InterceptedResponse
    TrafficInspector <|.. ConsoleTrafficInspector
```
<!-- CLASS_DIAGRAM_END -->

