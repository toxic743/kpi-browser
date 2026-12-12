package ua.kpi.browser.pages;

import java.util.List;

/** Сторінка для відповіді 503 Service Unavailable. */
public class ServiceUnavailablePage extends ErrorPageTemplate {

    private final String retryAfter;

    /** @param retryAfter значення заголовка Retry-After або null, якщо сервер його не надіслав */
    public ServiceUnavailablePage(String retryAfter) {
        this.retryAfter = retryAfter;
    }

    @Override
    protected String title() {
        return "503 — сервіс недоступний";
    }

    @Override
    protected String heading() {
        return "503. Сервіс тимчасово недоступний";
    }

    @Override
    protected String description(String url) {
        return "Сервер зараз не може обробити запит: він перевантажений "
                + "або на ньому тривають технічні роботи.";
    }

    @Override
    protected List<String> hints() {
        if (retryAfter != null && retryAfter.matches("\\d+")) {
            return List.of("Сервер просить повторити запит через " + retryAfter + " с.",
                    "Оновіть сторінку після цього часу.");
        }
        return List.of("Оновіть сторінку трохи згодом.");
    }

    @Override
    protected String details() {
        String base = "Код відповіді HTTP: 503 Service Unavailable";
        return retryAfter == null ? base : base + "; Retry-After: " + retryAfter;
    }
}
