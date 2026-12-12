package ua.kpi.browser.pages;

import java.util.List;

/**
 * Шаблонний метод (Template Method) побудови службової сторінки браузера.
 * Послідовність кроків і каркас розмітки зафіксовані в {@link #render(String)};
 * підкласи визначають лише зміст окремих кроків.
 */
public abstract class ErrorPageTemplate {

    /** Шаблонний метод: порядок кроків незмінний для всіх сторінок помилок. */
    public final String render(String url) {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html>\n<head>\n<title>")
                .append(escape(title())).append("</title>\n</head>\n<body>\n");
        html.append("<h1>").append(escape(heading())).append("</h1>\n");
        html.append("<p>").append(escape(description(url))).append("</p>\n");

        List<String> hints = hints();
        if (!hints.isEmpty()) {
            html.append("<h3>Що можна зробити</h3>\n<ul>\n");
            for (String hint : hints) {
                html.append("<li>").append(escape(hint)).append("</li>\n");
            }
            html.append("</ul>\n");
        }

        String details = details();
        if (!details.isBlank()) {
            html.append("<hr>\n<p><i>").append(escape(details)).append("</i></p>\n");
        }
        html.append("<p><i>Адреса: ").append(escape(url)).append("</i></p>\n");
        html.append("</body>\n</html>\n");
        return html.toString();
    }

    /** Заголовок вкладки. */
    protected abstract String title();

    /** Великий заголовок на сторінці. */
    protected abstract String heading();

    /** Пояснення, що сталося. */
    protected abstract String description(String url);

    /** Поради користувачеві. */
    protected abstract List<String> hints();

    /** Перехоплювач (hook): технічні подробиці, за замовчуванням відсутні. */
    protected String details() {
        return "";
    }

    protected static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
