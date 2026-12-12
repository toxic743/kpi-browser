package ua.kpi.browser.pages;

import ua.kpi.browser.util.HttpStatus;

import java.util.List;

/** Сторінка для решти кодів 4xx/5xx та нестандартних відповідей. */
public class GenericHttpErrorPage extends ErrorPageTemplate {

    private final int status;

    public GenericHttpErrorPage(int status) {
        this.status = status;
    }

    @Override
    protected String title() {
        return status + " — помилка";
    }

    @Override
    protected String heading() {
        return HttpStatus.describe(status);
    }

    @Override
    protected String description(String url) {
        if (status >= 500) {
            return "На сервері сталася помилка, і він не зміг виконати запит.";
        }
        if (status >= 400) {
            return switch (status) {
                case 401 -> "Для доступу до сторінки потрібна автентифікація.";
                case 403 -> "Сервер зрозумів запит, але відмовив у доступі до сторінки.";
                case 429 -> "Надіслано забагато запитів за короткий час.";
                default -> "Сервер не прийняв запит.";
            };
        }
        return "Сервер надіслав відповідь, яку браузер не може показати як сторінку.";
    }

    @Override
    protected List<String> hints() {
        return status >= 500
                ? List.of("Спробуйте оновити сторінку пізніше.")
                : List.of("Перевірте адресу або поверніться на попередню сторінку.");
    }

    @Override
    protected String details() {
        return "Код відповіді HTTP: " + HttpStatus.describe(status);
    }
}
