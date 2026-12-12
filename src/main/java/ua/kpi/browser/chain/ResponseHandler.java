package ua.kpi.browser.chain;

import ua.kpi.browser.net.HttpResponseData;

/**
 * Ланка ланцюжка обробників відповіді сервера (патерн Chain of Responsibility).
 * Кожна ланка або обробляє відповідь сама, або передає її наступній.
 */
public abstract class ResponseHandler {

    private ResponseHandler next;

    /** Приєднує наступну ланку й повертає її, щоб ланцюжок можна було будувати підряд. */
    public ResponseHandler linkWith(ResponseHandler next) {
        this.next = next;
        return next;
    }

    public final HandlingResult handle(HttpResponseData response, NavigationContext context) {
        if (canHandle(response)) {
            return process(response, context);
        }
        if (next == null) {
            throw new IllegalStateException("Жоден обробник не прийняв відповідь з кодом " + response.status());
        }
        return next.handle(response, context);
    }

    /** Чи належить відповідь до зони відповідальності цієї ланки. */
    protected abstract boolean canHandle(HttpResponseData response);

    protected abstract HandlingResult process(HttpResponseData response, NavigationContext context);

    protected String name() {
        return getClass().getSimpleName();
    }
}
