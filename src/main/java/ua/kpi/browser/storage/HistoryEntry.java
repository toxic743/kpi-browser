package ua.kpi.browser.storage;

/** Запис журналу відвідувань разом із кількістю ресурсів сторінки. */
public record HistoryEntry(long id, String url, String title, int statusCode, long visitedAt, int resourceCount) {
}
