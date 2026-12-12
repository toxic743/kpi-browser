package ua.kpi.browser.chain;

import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.pages.BadGatewayPage;
import ua.kpi.browser.pages.ErrorPageTemplate;
import ua.kpi.browser.pages.ServiceUnavailablePage;

/** Відповіді 502 і 503: сервер або шлюз тимчасово не може обслужити запит. */
public class GatewayErrorHandler extends ResponseHandler {

    @Override
    protected boolean canHandle(HttpResponseData response) {
        return response.status() == 502 || response.status() == 503;
    }

    @Override
    protected HandlingResult process(HttpResponseData response, NavigationContext context) {
        ErrorPageTemplate page = response.status() == 502
                ? new BadGatewayPage()
                : new ServiceUnavailablePage(response.header("retry-after"));
        return HandlingResult.page(page.render(response.url()), name());
    }
}
