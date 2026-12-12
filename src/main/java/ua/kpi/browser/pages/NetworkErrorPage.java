package ua.kpi.browser.pages;

import java.util.List;

/** Сторінка для випадку, коли відповіді від сервера немає взагалі. */
public class NetworkErrorPage extends ErrorPageTemplate {

    private final String reason;
    private final boolean demoHint;

    public NetworkErrorPage(String reason) {
        this(reason, false);
    }

    /** @param demoHint адреса належить вбудованому демо-сайту, а демо-сервер вимкнено */
    public NetworkErrorPage(String reason, boolean demoHint) {
        this.reason = reason == null ? "" : reason;
        this.demoHint = demoHint;
    }

    @Override
    protected String title() {
        return "Сайт недоступний";
    }

    @Override
    protected String heading() {
        return "Не вдалося відкрити сторінку";
    }

    @Override
    protected String description(String url) {
        return "Браузер не отримав відповіді від сервера. Копії сторінки немає "
                + "ні в локальному кеші, ні у вузлів P2P-мережі.";
    }

    @Override
    protected List<String> hints() {
        if (demoHint) {
            return List.of(
                    "Це адреса вбудованого демо-сайту, а демо-сервер зараз вимкнено.",
                    "Запустіть його: меню «Інструменти» → «Запустити демо-сервер» "
                            + "або посилання на стартовій сторінці.");
        }
        return List.of(
                "Перевірте адресу та з'єднання з мережею.",
                "Підключіться до P2P-вузла, який уже відкривав цю сторінку (меню «P2P»).");
    }

    @Override
    protected String details() {
        return reason.isBlank() ? "" : "Причина: " + reason;
    }
}
