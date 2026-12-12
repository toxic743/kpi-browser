package ua.kpi.browser.chain;

import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.pages.NotFoundPage;

/** Відповідь 404: сторінка «не знайдено». */
public class NotFoundHandler extends ResponseHandler {

    @Override
    protected boolean canHandle(HttpResponseData response) {
        return response.status() == 404;
    }

    @Override
    protected HandlingResult process(HttpResponseData response, NavigationContext context) {
        return HandlingResult.page(new NotFoundPage().render(response.url()), name());
    }
}
