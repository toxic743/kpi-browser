package ua.kpi.browser.storage;

/** Ресурс сторінки у вигляді, придатному для збереження в журналі відвідувань. */
public record ResourceRecord(String type, String url, int statusCode, int sizeBytes) {
}
