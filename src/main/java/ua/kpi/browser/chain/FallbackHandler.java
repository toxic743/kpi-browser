package ua.kpi.browser.chain;

import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.pages.GenericHttpErrorPage;

/**
 * Остання ланка: приймає все, що не обробили попередні
 * (інші 4xx і 5xx, 3xx без Location, нестандартні коди).
 */
public class FallbackHandler extends ResponseHandler {

    @Override
    protected boolean canHandle(HttpResponseData response) {
        return true;
    }

    @Override
    protected HandlingResult process(HttpResponseData response, NavigationContext context) {
        return HandlingResult.page(new GenericHttpErrorPage(response.status()).render(response.url()), name());
    }
}
