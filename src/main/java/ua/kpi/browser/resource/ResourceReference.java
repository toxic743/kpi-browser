package ua.kpi.browser.resource;

/**
 * Згадка про ресурс, знайдена в документі.
 * Для зовнішнього ресурсу задано url, для вбудованого (style, script без src) — inlineContent.
 */
public record ResourceReference(ResourceType type, String url, String inlineContent, String label) {

    public boolean isInline() {
        return url == null;
    }
}
