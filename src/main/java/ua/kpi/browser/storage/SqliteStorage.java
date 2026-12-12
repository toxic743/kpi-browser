package ua.kpi.browser.storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Сховище на основі вбудованої СУБД SQLite (доступ через JDBC).
 * Одне з'єднання на застосунок; методи синхронізовані, бо до сховища
 * звертаються і потік інтерфейсу, і потоки завантаження ресурсів, і P2P-вузол.
 */
public class SqliteStorage implements Storage {

    private static final String[] SCHEMA = {
            """
            CREATE TABLE IF NOT EXISTS history (
                id          INTEGER PRIMARY KEY AUTOINCREMENT,
                url         TEXT    NOT NULL,
                title       TEXT    NOT NULL DEFAULT '',
                status_code INTEGER NOT NULL,
                visited_at  INTEGER NOT NULL
            )""",
            """
            CREATE TABLE IF NOT EXISTS visit_resources (
                id          INTEGER PRIMARY KEY AUTOINCREMENT,
                history_id  INTEGER NOT NULL REFERENCES history(id) ON DELETE CASCADE,
                type        TEXT    NOT NULL,
                url         TEXT    NOT NULL,
                status_code INTEGER NOT NULL,
                size_bytes  INTEGER NOT NULL
            )""",
            "CREATE INDEX IF NOT EXISTS idx_visit_resources_history ON visit_resources(history_id)",
            """
            CREATE TABLE IF NOT EXISTS bookmarks (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                url        TEXT    NOT NULL UNIQUE,
                title      TEXT    NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )""",
            """
            CREATE TABLE IF NOT EXISTS cache (
                url          TEXT    PRIMARY KEY,
                content_type TEXT    NOT NULL DEFAULT '',
                body         BLOB    NOT NULL,
                saved_at     INTEGER NOT NULL
            )""",
            """
            CREATE TABLE IF NOT EXISTS peers (
                id        INTEGER PRIMARY KEY AUTOINCREMENT,
                host      TEXT    NOT NULL,
                port      INTEGER NOT NULL,
                last_seen INTEGER NOT NULL,
                UNIQUE (host, port)
            )"""
    };

    private final Connection connection;
    private final String path;

    public SqliteStorage(String path) throws SQLException {
        this.path = path;
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            for (String ddl : SCHEMA) {
                st.execute(ddl);
            }
        }
    }

    @Override
    public synchronized long addVisit(String url, String title, int statusCode, List<ResourceRecord> resources) {
        try {
            connection.setAutoCommit(false);
            long id;
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO history (url, title, status_code, visited_at) VALUES (?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, url);
                ps.setString(2, title == null ? "" : title);
                ps.setInt(3, statusCode);
                ps.setLong(4, System.currentTimeMillis());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    id = keys.next() ? keys.getLong(1) : -1;
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO visit_resources (history_id, type, url, status_code, size_bytes) VALUES (?, ?, ?, ?, ?)")) {
                for (ResourceRecord r : resources) {
                    ps.setLong(1, id);
                    ps.setString(2, r.type());
                    ps.setString(3, r.url());
                    ps.setInt(4, r.statusCode());
                    ps.setInt(5, r.sizeBytes());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            connection.commit();
            return id;
        } catch (SQLException e) {
            rollbackQuietly();
            throw new StorageException("Не вдалося зберегти відвідування", e);
        } finally {
            restoreAutoCommit();
        }
    }

    @Override
    public synchronized List<HistoryEntry> history(int limit) {
        String sql = """
                SELECT h.id, h.url, h.title, h.status_code, h.visited_at, COUNT(r.id) AS resource_count
                FROM history h
                LEFT JOIN visit_resources r ON r.history_id = h.id
                GROUP BY h.id
                ORDER BY h.visited_at DESC, h.id DESC
                LIMIT ?""";
        List<HistoryEntry> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new HistoryEntry(rs.getLong(1), rs.getString(2), rs.getString(3),
                            rs.getInt(4), rs.getLong(5), rs.getInt(6)));
                }
            }
        } catch (SQLException e) {
            throw new StorageException("Не вдалося прочитати історію", e);
        }
        return result;
    }

    @Override
    public synchronized void clearHistory() {
        // Записи visit_resources видаляються каскадно.
        execute("DELETE FROM history");
    }

    @Override
    public synchronized void addBookmark(String url, String title) {
        execute("INSERT OR IGNORE INTO bookmarks (url, title, created_at) VALUES (?, ?, ?)",
                url, title == null ? "" : title, System.currentTimeMillis());
    }

    @Override
    public synchronized void removeBookmark(String url) {
        execute("DELETE FROM bookmarks WHERE url = ?", url);
    }

    @Override
    public synchronized boolean isBookmarked(String url) {
        try (PreparedStatement ps = connection.prepareStatement("SELECT 1 FROM bookmarks WHERE url = ?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new StorageException("Не вдалося перевірити закладку", e);
        }
    }

    @Override
    public synchronized List<Bookmark> bookmarks() {
        List<Bookmark> result = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, url, title, created_at FROM bookmarks ORDER BY created_at DESC, id DESC")) {
            while (rs.next()) {
                result.add(new Bookmark(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4)));
            }
        } catch (SQLException e) {
            throw new StorageException("Не вдалося прочитати закладки", e);
        }
        return result;
    }

    @Override
    public synchronized void putCache(CacheEntry entry) {
        execute("INSERT OR REPLACE INTO cache (url, content_type, body, saved_at) VALUES (?, ?, ?, ?)",
                entry.url(), entry.contentType(), entry.body(), entry.savedAt());
    }

    @Override
    public synchronized Optional<CacheEntry> getCache(String url) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT url, content_type, body, saved_at FROM cache WHERE url = ?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new CacheEntry(rs.getString(1), rs.getString(2), rs.getBytes(3), rs.getLong(4)));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new StorageException("Не вдалося прочитати кеш", e);
        }
    }

    @Override
    public synchronized void clearCache() {
        execute("DELETE FROM cache");
    }

    @Override
    public synchronized void savePeer(PeerAddress peer) {
        execute("INSERT OR REPLACE INTO peers (host, port, last_seen) VALUES (?, ?, ?)",
                peer.host(), peer.port(), System.currentTimeMillis());
    }

    @Override
    public synchronized void removePeer(PeerAddress peer) {
        execute("DELETE FROM peers WHERE host = ? AND port = ?", peer.host(), peer.port());
    }

    @Override
    public synchronized List<PeerAddress> peers() {
        List<PeerAddress> result = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT host, port FROM peers ORDER BY host, port")) {
            while (rs.next()) {
                result.add(new PeerAddress(rs.getString(1), rs.getInt(2)));
            }
        } catch (SQLException e) {
            throw new StorageException("Не вдалося прочитати список вузлів", e);
        }
        return result;
    }

    @Override
    public String describe() {
        return "SQLite: " + path;
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // закриття під час завершення роботи: нічого корисного зробити вже не можна
        }
    }

    private void execute(String sql, Object... params) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Помилка запиту до бази даних", e);
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // первинну помилку вже буде передано далі
        }
    }

    private void restoreAutoCommit() {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException ignored) {
            // з'єднання зіпсоване; наступний запит повідомить про це
        }
    }
}
