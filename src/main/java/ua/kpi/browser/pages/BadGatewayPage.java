package ua.kpi.browser.pages;

import java.util.List;

/** Сторінка для відповіді 502 Bad Gateway. */
public class BadGatewayPage extends ErrorPageTemplate {

    @Override
    protected String title() {
        return "502 — помилка шлюзу";
    }

    @Override
    protected String heading() {
        return "502. Помилка шлюзу";
    }

    @Override
    protected String description(String url) {
        return "Проміжний сервер (шлюз або проксі) отримав некоректну відповідь від сервера, "
                + "який мав обробити запит. Проблема на боці сайту, а не вашого комп'ютера.";
    }

    @Override
    protected List<String> hints() {
        return List.of(
                "Оновіть сторінку за кілька хвилин.",
                "Перевірте, чи відкриваються інші сторінки цього сайту.");
    }

    @Override
    protected String details() {
        return "Код відповіді HTTP: 502 Bad Gateway";
    }
}
