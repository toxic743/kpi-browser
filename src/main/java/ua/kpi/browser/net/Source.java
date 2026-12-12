package ua.kpi.browser.net;

/** Звідки фактично отримано вміст. */
public enum Source {
    NETWORK("мережа"),
    CACHE("локальний кеш"),
    PEER("P2P-вузол"),
    INTERNAL("браузер");

    private final String title;

    Source(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
