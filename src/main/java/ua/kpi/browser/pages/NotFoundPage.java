package ua.kpi.browser.pages;

import java.util.List;

/** Сторінка для відповіді 404 Not Found. */
public class NotFoundPage extends ErrorPageTemplate {

    @Override
    protected String title() {
        return "404 — сторінку не знайдено";
    }

    @Override
    protected String heading() {
        return "404. Сторінку не знайдено";
    }

    @Override
    protected String description(String url) {
        return "Сервер відповів, але за цією адресою нічого немає. "
                + "Можливо, сторінку видалили, перемістили або в адресі є помилка.";
    }

    @Override
    protected List<String> hints() {
        return List.of(
                "Перевірте, чи правильно введено адресу.",
                "Поверніться на попередню сторінку кнопкою «Назад».",
                "Спробуйте відкрити головну сторінку сайту.");
    }

    @Override
    protected String details() {
        return "Код відповіді HTTP: 404 Not Found";
    }
}
