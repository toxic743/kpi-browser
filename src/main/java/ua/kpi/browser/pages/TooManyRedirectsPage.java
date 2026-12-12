package ua.kpi.browser.pages;

import java.util.List;

/** Сторінка для зациклених або надто довгих ланцюжків перенаправлень. */
public class TooManyRedirectsPage extends ErrorPageTemplate {

    private final int limit;

    public TooManyRedirectsPage(int limit) {
        this.limit = limit;
    }

    @Override
    protected String title() {
        return "Забагато перенаправлень";
    }

    @Override
    protected String heading() {
        return "Забагато перенаправлень";
    }

    @Override
    protected String description(String url) {
        return "Сайт перенаправляє запит знову і знову, тож відкрити сторінку неможливо. "
                + "Найчастіше це помилка в налаштуваннях сайту.";
    }

    @Override
    protected List<String> hints() {
        return List.of("Спробуйте відкрити іншу сторінку цього сайту.");
    }

    @Override
    protected String details() {
        return "Перехід зупинено після " + limit + " перенаправлень поспіль.";
    }
}
