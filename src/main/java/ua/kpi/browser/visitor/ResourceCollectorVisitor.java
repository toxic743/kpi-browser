package ua.kpi.browser.visitor;

import ua.kpi.browser.dom.ElementNode;
import ua.kpi.browser.dom.NodeVisitor;
import ua.kpi.browser.resource.ResourceReference;
import ua.kpi.browser.resource.ResourceType;
import ua.kpi.browser.util.UrlUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Відвідувач, що збирає з документа посилання на підключені ресурси:
 * таблиці стилів, сценарії та зображення (зовнішні й вбудовані).
 */
public class ResourceCollectorVisitor implements NodeVisitor {

    private final List<ResourceReference> references = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private String baseUrl;
    private int inlineStyles;
    private int inlineScripts;

    public ResourceCollectorVisitor(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public List<ResourceReference> getReferences() {
        return references;
    }

    @Override
    public boolean enterElement(ElementNode element) {
        switch (element.getTagName()) {
            case "base" -> {
                // <base href> змінює адресу, відносно якої розв'язуються посилання.
                String href = UrlUtils.resolve(baseUrl, element.getAttribute("href"));
                if (href != null) {
                    baseUrl = href;
                }
            }
            case "link" -> {
                String rel = String.valueOf(element.getAttribute("rel")).toLowerCase(Locale.ROOT);
                if (rel.contains("stylesheet")) {
                    addExternal(ResourceType.STYLESHEET, element.getAttribute("href"));
                } else if (rel.contains("icon")) {
                    addExternal(ResourceType.IMAGE, element.getAttribute("href"));
                }
            }
            case "style" -> {
                String css = element.textContent();
                if (!css.isBlank()) {
                    inlineStyles++;
                    references.add(new ResourceReference(ResourceType.STYLESHEET, null, css,
                            "<style> №" + inlineStyles + " (вбудований)"));
                }
            }
            case "script" -> {
                if (element.hasAttribute("src")) {
                    addExternal(ResourceType.SCRIPT, element.getAttribute("src"));
                } else {
                    String code = element.textContent();
                    if (!code.isBlank()) {
                        inlineScripts++;
                        references.add(new ResourceReference(ResourceType.SCRIPT, null, code,
                                "<script> №" + inlineScripts + " (вбудований)"));
                    }
                }
            }
            case "img" -> addExternal(ResourceType.IMAGE, element.getAttribute("src"));
            default -> {
                // решта елементів ресурсів не підключає
            }
        }
        return true;
    }

    private void addExternal(ResourceType type, String reference) {
        String url = UrlUtils.resolve(baseUrl, reference);
        // Той самий файл, згаданий кілька разів, завантажуємо один раз.
        if (url != null && seen.add(url)) {
            references.add(new ResourceReference(type, url, null, url));
        }
    }
}
