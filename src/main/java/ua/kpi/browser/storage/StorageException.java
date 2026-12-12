package ua.kpi.browser.storage;

/** Помилка роботи зі сховищем. */
public class StorageException extends RuntimeException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
