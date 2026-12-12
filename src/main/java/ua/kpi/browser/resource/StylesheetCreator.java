package ua.kpi.browser.resource;

/** Створює таблиці стилів. */
public class StylesheetCreator extends ResourceCreator {

    @Override
    protected Resource createResource(ResourceReference reference) {
        return new StylesheetResource(reference);
    }
}
