package ua.kpi.browser.storage;

/** Адреса вузла P2P-мережі. */
public record PeerAddress(String host, int port) {

    @Override
    public String toString() {
        return host + ":" + port;
    }
}
