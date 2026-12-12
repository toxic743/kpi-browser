package ua.kpi.browser.storage;

/** Закладка користувача. */
public record Bookmark(long id, String url, String title, long createdAt) {
}
