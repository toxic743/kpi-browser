package ua.kpi.browser.storage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Сховище в оперативній пам'яті. Використовується в тестах і як запасний варіант,
 * коли драйвер SQLite недоступний: дані живуть до закриття програми.
 */
public class InMemoryStorage implements Storage {

    private final List<HistoryEntry> history = new ArrayList<>();
    private final Map<String, Bookmark> bookmarks = new LinkedHashMap<>();
    private final Map<String, CacheEntry> cache = new LinkedHashMap<>();
    private final Set<PeerAddress> peers = new LinkedHashSet<>();
    private long nextId = 1;

    @Override
    public synchronized long addVisit(String url, String title, int statusCode, List<ResourceRecord> resources) {
        long id = nextId++;
        history.add(0, new HistoryEntry(id, url, title, statusCode, System.currentTimeMillis(), resources.size()));
        return id;
    }

    @Override
    public synchronized List<HistoryEntry> history(int limit) {
        return new ArrayList<>(history.subList(0, Math.min(limit, history.size())));
    }

    @Override
    public synchronized void clearHistory() {
        history.clear();
    }

    @Override
    public synchronized void addBookmark(String url, String title) {
        bookmarks.putIfAbsent(url, new Bookmark(nextId++, url, title, System.currentTimeMillis()));
    }

    @Override
    public synchronized void removeBookmark(String url) {
        bookmarks.remove(url);
    }

    @Override
    public synchronized boolean isBookmarked(String url) {
        return bookmarks.containsKey(url);
    }

    @Override
    public synchronized List<Bookmark> bookmarks() {
        return new ArrayList<>(bookmarks.values());
    }

    @Override
    public synchronized void putCache(CacheEntry entry) {
        cache.put(entry.url(), entry);
    }

    @Override
    public synchronized Optional<CacheEntry> getCache(String url) {
        return Optional.ofNullable(cache.get(url));
    }

    @Override
    public synchronized void clearCache() {
        cache.clear();
    }

    @Override
    public synchronized void savePeer(PeerAddress peer) {
        peers.add(peer);
    }

    @Override
    public synchronized void removePeer(PeerAddress peer) {
        peers.remove(peer);
    }

    @Override
    public synchronized List<PeerAddress> peers() {
        return new ArrayList<>(peers);
    }

    @Override
    public String describe() {
        return "пам'ять (дані не зберігаються між запусками)";
    }

    @Override
    public void close() {
    }
}
