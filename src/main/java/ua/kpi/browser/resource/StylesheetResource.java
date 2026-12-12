package ua.kpi.browser.resource;

/** Таблиця стилів: зовнішній файл або вміст тегу style. */
public class StylesheetResource extends Resource {

    public StylesheetResource(ResourceReference reference) {
        super(reference);
    }

    @Override
    public ResourceType getType() {
        return ResourceType.STYLESHEET;
    }
}
