package ua.kpi.browser.storage;

/** Збережена копія відповіді сервера. */
public record CacheEntry(String url, String contentType, byte[] body, long savedAt) {
}
