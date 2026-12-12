package ua.kpi.browser.net;

import java.util.Optional;

/** Пошук копії ресурсу в інших вузлів однорангової мережі. */
public interface PeerLookup {

    Optional<HttpResponseData> requestFromPeers(String url);
}
