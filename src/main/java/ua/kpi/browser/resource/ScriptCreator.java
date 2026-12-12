package ua.kpi.browser.resource;

/** Створює сценарії JavaScript. */
public class ScriptCreator extends ResourceCreator {

    @Override
    protected Resource createResource(ResourceReference reference) {
        return new ScriptResource(reference);
    }
}
