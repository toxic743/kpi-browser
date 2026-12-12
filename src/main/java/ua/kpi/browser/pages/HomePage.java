package ua.kpi.browser.pages;

/** Вбудована стартова сторінка about:home. */
public final class HomePage {

    private HomePage() {
    }

    /** Адреса службового посилання, що вмикає демо-сервер. */
    public static final String START_DEMO = "about:start-demo";

    public static String render(int demoPort, boolean demoRunning) {
        String demo = "http://localhost:" + demoPort;
        String status = demoRunning
                ? "<p><b>Демо-сервер працює</b> на порту " + demoPort + ". Посилання нижче відкривають його сторінки.</p>"
                : "<p><b>Демо-сервер вимкнено.</b> <a href=\"" + START_DEMO + "\">Запустити демо-сервер</a>"
                  + " — після цього посилання нижче запрацюють.</p>";
        return """
                <!DOCTYPE html>
                <html>
                <head><title>Стартова сторінка</title></head>
                <body>
                <h1>KPI Browser</h1>
                <p>Введіть адресу сайту в рядок угорі й натисніть Enter.
                Вкладки під адресним рядком показують сторінку, структуру HTML-документа,
                його код, підключені CSS та JavaScript, усі ресурси й журнал мережевих запитів.</p>
                <h3>Демонстраційний сервер</h3>
                <p>Щоб перевірити обробку кодів HTTP без інтернету, скористайтеся вбудованим
                демо-сайтом. Його також можна запустити через меню «Інструменти».</p>
                %2$s
                <ul>
                <li><a href="%1$s/">Головна сторінка демо-сайту</a> — CSS, JavaScript, зображення</li>
                <li><a href="%1$s/old-page">Перенаправлення 301</a></li>
                <li><a href="%1$s/chain">Ланцюжок перенаправлень 302 → 301</a></li>
                <li><a href="%1$s/loop">Зациклене перенаправлення</a></li>
                <li><a href="%1$s/missing">Сторінка 404</a></li>
                <li><a href="%1$s/bad-gateway">Сторінка 502</a></li>
                <li><a href="%1$s/maintenance">Сторінка 503</a></li>
                </ul>
                </body>
                </html>
                """.formatted(demo, status);
    }
}
