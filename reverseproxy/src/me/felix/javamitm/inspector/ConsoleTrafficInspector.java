package me.felix.javamitm.inspector;

import java.time.Duration;

public class ConsoleTrafficInspector implements TrafficInspector {

    @Override
    public void onRequest(final InterceptedRequest request) {



        System.out.println("[#" + request.id() + "] --> " + request.method() + " " + request.uri());
    }

    @Override
    public void onResponse(final InterceptedRequest request, final InterceptedResponse response) {
        final long ms = Duration.between(request.timestamp(), response.timestamp()).toMillis();
        System.out.println("[#" + request.id() + "] <-- " + response.statusCode() + " (" + ms + " ms, " + response.body().length + " bytes)");
    }
}