package ua.kpi.browser.chain;

/**
 * Рішення ланцюжка обробників: або перейти за новою адресою,
 * або показати готовий HTML-документ.
 */
public final class HandlingResult {

    private final String redirectUrl;
    private final String html;
    private final String handlerName;

    private HandlingResult(String redirectUrl, String html, String handlerName) {
        this.redirectUrl = redirectUrl;
        this.html = html;
        this.handlerName = handlerName;
    }

    public static HandlingResult redirect(String url, String handlerName) {
        return new HandlingResult(url, null, handlerName);
    }

    public static HandlingResult page(String html, String handlerName) {
        return new HandlingResult(null, html, handlerName);
    }

    public boolean isRedirect() {
        return redirectUrl != null;
    }

    public String getRedirectUrl() {
        return redirectUrl;
    }

    public String getHtml() {
        return html;
    }

    /** Назва обробника, який ухвалив рішення (для журналу мережі). */
    public String getHandlerName() {
        return handlerName;
    }
}
