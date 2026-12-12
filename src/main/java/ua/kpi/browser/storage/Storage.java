package ua.kpi.browser.storage;

import java.util.List;
import java.util.Optional;

/**
 * Довготривале сховище браузера: журнал відвідувань, закладки, кеш і відомі P2P-вузли.
 * Решта системи залежить лише від цього інтерфейсу, а не від конкретної СУБД.
 */
public interface Storage extends AutoCloseable {

    long addVisit(String url, String title, int statusCode, List<ResourceRecord> resources);

    List<HistoryEntry> history(int limit);

    void clearHistory();

    void addBookmark(String url, String title);

    void removeBookmark(String url);

    boolean isBookmarked(String url);

    List<Bookmark> bookmarks();

    void putCache(CacheEntry entry);

    Optional<CacheEntry> getCache(String url);

    void clearCache();

    void savePeer(PeerAddress peer);

    void removePeer(PeerAddress peer);

    List<PeerAddress> peers();

    /** Короткий опис сховища для рядка стану. */
    String describe();

    @Override
    void close();
}
