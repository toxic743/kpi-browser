package ua.kpi.browser.resource;

/** Сценарій JavaScript: зовнішній файл або вміст тегу script. */
public class ScriptResource extends Resource {

    public ScriptResource(ResourceReference reference) {
        super(reference);
    }

    @Override
    public ResourceType getType() {
        return ResourceType.SCRIPT;
    }
}
