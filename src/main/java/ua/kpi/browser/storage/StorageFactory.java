package ua.kpi.browser.storage;

/** Відкриває сховище: SQLite, а якщо драйвера немає — сховище в пам'яті. */
public final class StorageFactory {

    private StorageFactory() {
    }

    public static Storage open(String databasePath) {
        try {
            Class.forName("org.sqlite.JDBC");
            return new SqliteStorage(databasePath);
        } catch (ClassNotFoundException e) {
            System.err.println("Драйвер SQLite не знайдено в classpath: дані зберігатимуться лише в пам'яті.");
        } catch (Exception e) {
            System.err.println("Не вдалося відкрити базу даних " + databasePath + ": " + e.getMessage()
                    + ". Дані зберігатимуться лише в пам'яті.");
        }
        return new InMemoryStorage();
    }
}
