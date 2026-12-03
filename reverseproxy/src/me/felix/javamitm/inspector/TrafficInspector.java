package me.felix.javamitm.inspector;

public interface TrafficInspector {
    void onRequest(final InterceptedRequest request);
    void onResponse(final InterceptedRequest request, final InterceptedResponse response);
}
