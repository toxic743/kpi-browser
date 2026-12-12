package ua.kpi.browser.resource;

/** Створює зображення. */
public class ImageCreator extends ResourceCreator {

    @Override
    protected Resource createResource(ResourceReference reference) {
        return new ImageResource(reference);
    }
}
