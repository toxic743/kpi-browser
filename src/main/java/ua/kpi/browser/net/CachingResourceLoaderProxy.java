package ua.kpi.browser.net;

import ua.kpi.browser.storage.CacheEntry;
import ua.kpi.browser.storage.Storage;
import ua.kpi.browser.util.UrlUtils;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Замісник (Proxy) реального завантажувача.
 * Перед зверненням у мережу перевіряє локальний кеш, після успішної відповіді
 * поповнює його, а якщо сервер недосяжний — шукає копію у власному кеші
 * та у вузлів P2P-мережі.
 */
public class CachingResourceLoaderProxy implements ResourceLoader {

    /** Скільки часу збережена копія вважається свіжою. */
    public static final long FRESH_MILLIS = 5 * 60 * 1000L;
    /** Більші відповіді в кеш не кладемо. */
    private static final int MAX_CACHED_BYTES = 5 * 1024 * 1024;

    private final ResourceLoader real;
    private final Storage storage;
    private final PeerLookup peers;
    private final Set<String> invalidated = ConcurrentHashMap.newKeySet();

    public CachingResourceLoaderProxy(ResourceLoader real, Storage storage, PeerLookup peers) {
        this.real = real;
        this.storage = storage;
        this.peers = peers;
    }

    @Override
    public void invalidate(String url) {
        invalidated.add(UrlUtils.stripFragment(url));
    }

    @Override
    public HttpResponseData load(String url) throws IOException {
        String key = UrlUtils.stripFragment(url);
        boolean forced = invalidated.remove(key);
        Optional<CacheEntry> cached = readCache(key);

        if (!forced && cached.isPresent()
                && System.currentTimeMillis() - cached.get().savedAt() < FRESH_MILLIS) {
            return fromEntry(cached.get(), Source.CACHE);
        }

        try {
            HttpResponseData response = real.load(key);
            if (response.status() == 200 && response.body().length <= MAX_CACHED_BYTES) {
                writeCache(new CacheEntry(key, safeType(response), response.body(), System.currentTimeMillis()));
            }
            return response;
        } catch (IOException networkError) {
            // Сервер недосяжний: застаріла копія краща за сторінку помилки.
            if (cached.isPresent()) {
                return fromEntry(cached.get(), Source.CACHE);
            }
            Optional<HttpResponseData> fromPeer = peers.requestFromPeers(key);
            if (fromPeer.isPresent()) {
                HttpResponseData copy = fromPeer.get();
                writeCache(new CacheEntry(key, safeType(copy), copy.body(), System.currentTimeMillis()));
                return copy;
            }
            throw networkError;
        }
    }

    /** Збій сховища не повинен зривати завантаження: тоді кеш просто не використовується. */
    private Optional<CacheEntry> readCache(String key) {
        try {
            return storage.getCache(key);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private void writeCache(CacheEntry entry) {
        try {
            storage.putCache(entry);
        } catch (RuntimeException ignored) {
            // копію не збережено, але відповідь однаково буде показано
        }
    }

    private static String safeType(HttpResponseData response) {
        String type = response.header("content-type");
        return type == null ? "" : type;
    }

    private static HttpResponseData fromEntry(CacheEntry entry, Source source) {
        return new HttpResponseData(entry.url(), 200,
                Map.of("content-type", entry.contentType()), entry.body(), source);
    }
}
