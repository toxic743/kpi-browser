package ua.kpi.browser.net;

import java.io.IOException;

/**
 * Спільний інтерфейс реального завантажувача та його замісника (патерн Proxy).
 * Клієнтський код не знає, з ким саме працює.
 */
public interface ResourceLoader {

    /**
     * Виконує один GET-запит без автоматичного переходу за перенаправленнями.
     *
     * @throws IOException якщо відповіді від сервера отримати не вдалося
     */
    HttpResponseData load(String url) throws IOException;

    /** Вимагає, щоб наступний запит за цією адресою пішов у мережу. */
    default void invalidate(String url) {
    }
}
