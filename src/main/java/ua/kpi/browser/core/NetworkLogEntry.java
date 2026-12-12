package ua.kpi.browser.core;

import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.net.Source;

/** Рядок журналу мережі: один запит і те, чим він закінчився. Код 0 — відповіді не було. */
public record NetworkLogEntry(long time, String url, int status, String contentType, int size,
                              Source source, String note) {

    public static NetworkLogEntry of(HttpResponseData response, String note) {
        return new NetworkLogEntry(System.currentTimeMillis(), response.url(), response.status(),
                response.contentType(), response.body().length, response.source(), note);
    }

    public static NetworkLogEntry failure(String url, String note) {
        return new NetworkLogEntry(System.currentTimeMillis(), url, 0, "", 0, Source.NETWORK, note);
    }
}
