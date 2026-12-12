package ua.kpi.browser.resource;

/** Види ресурсів, підключених до сторінки. */
public enum ResourceType {
    STYLESHEET("CSS"),
    SCRIPT("JavaScript"),
    IMAGE("Зображення");

    private final String title;

    ResourceType(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
