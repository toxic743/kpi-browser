package ua.kpi.browser.chain;

import ua.kpi.browser.net.HttpResponseData;

/** Відповіді 2xx: показуємо отриманий вміст. */
public class SuccessHandler extends ResponseHandler {

    @Override
    protected boolean canHandle(HttpResponseData response) {
        return response.status() >= 200 && response.status() < 300;
    }

    @Override
    protected HandlingResult process(HttpResponseData response, NavigationContext context) {
        String type = response.contentType();
        String html;
        if (type.isEmpty() || type.contains("html")) {
            html = response.text();
        } else if (type.startsWith("image/")) {
            // Зображення, відкрите напряму, загортаємо в мінімальний документ.
            html = "<html><head><title>Зображення</title></head><body><img src=\""
                    + escape(response.url()) + "\" alt=\"зображення\"></body></html>";
        } else if (type.startsWith("text/") || type.contains("json") || type.contains("javascript")
                || type.contains("xml")) {
            html = "<html><head><title>" + escape(type) + "</title></head><body><pre>"
                    + escape(response.text()) + "</pre></body></html>";
        } else {
            html = "<html><head><title>Невідомий тип вмісту</title></head><body>"
                    + "<h1>Цей вміст неможливо показати</h1><p>Сервер надіслав дані типу <b>"
                    + escape(type) + "</b> (" + response.body().length + " байт). "
                    + "Браузер показує лише HTML, текст і зображення.</p></body></html>";
        }
        return HandlingResult.page(html, name());
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
