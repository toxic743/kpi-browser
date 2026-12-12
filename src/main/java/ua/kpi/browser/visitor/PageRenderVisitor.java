package ua.kpi.browser.visitor;

import ua.kpi.browser.dom.ElementNode;
import ua.kpi.browser.dom.NodeVisitor;
import ua.kpi.browser.dom.TextNode;
import ua.kpi.browser.resource.ImageResource;
import ua.kpi.browser.util.UrlUtils;

import java.util.Map;
import java.util.Set;

/**
 * Відвідувач, що перетворює дерево документа на спрощену розмітку для показу:
 * лишає текст, заголовки, списки, таблиці, посилання й завантажені зображення,
 * відкидає сценарії, стилі та службові елементи.
 */
public class PageRenderVisitor implements NodeVisitor {

    private static final int MAX_IMAGE_WIDTH = 640;

    /** Піддерева, які не показуються. */
    private static final Set<String> SKIPPED = Set.of(
            "head", "script", "style", "noscript", "template", "svg", "iframe", "object",
            "select", "canvas", "video", "audio", "title", "meta", "link", "base");

    /** Теги, що переносяться у вихідну розмітку без атрибутів. */
    private static final Set<String> KEPT = Set.of(
            "h1", "h2", "h3", "h4", "h5", "h6", "p", "ul", "ol", "li", "b", "strong", "i", "em",
            "u", "pre", "code", "blockquote", "table", "tr", "td", "th", "dl", "dt", "dd",
            "sub", "sup", "small", "center");

    /** Структурні блоки подаються як div. */
    private static final Set<String> BLOCKS = Set.of(
            "div", "section", "article", "header", "footer", "nav", "main", "aside",
            "figure", "figcaption", "form", "address", "fieldset");

    private final StringBuilder out = new StringBuilder("<html><body>");
    private final String baseUrl;
    private final Map<String, ImageResource> images;
    private int preDepth;

    /**
     * @param images успішно завантажені зображення за їхніми абсолютними адресами
     */
    public PageRenderVisitor(String baseUrl, Map<String, ImageResource> images) {
        this.baseUrl = baseUrl;
        this.images = images;
    }

    public String getHtml() {
        return out + "</body></html>";
    }

    @Override
    public boolean enterElement(ElementNode element) {
        String tag = element.getTagName();
        if (SKIPPED.contains(tag)) {
            return false;
        }
        if (KEPT.contains(tag)) {
            if (tag.equals("pre")) {
                preDepth++;
            }
            out.append(tag.equals("table") ? "<table cellpadding=\"3\">" : "<" + tag + ">");
        } else if (BLOCKS.contains(tag)) {
            out.append("<div>");
        } else {
            switch (tag) {
                case "br" -> out.append("<br>");
                case "hr" -> out.append("<hr>");
                case "a" -> {
                    String href = linkTarget(element);
                    out.append(href == null ? "<span>" : "<a href=\"" + escape(href) + "\">");
                }
                case "img" -> appendImage(element);
                default -> {
                    // span, font, label тощо: сам тег не потрібен, показуємо лише вміст
                }
            }
        }
        return true;
    }

    @Override
    public void leaveElement(ElementNode element) {
        String tag = element.getTagName();
        if (SKIPPED.contains(tag)) {
            return;
        }
        if (KEPT.contains(tag)) {
            if (tag.equals("pre")) {
                preDepth--;
            }
            out.append("</").append(tag).append(">");
        } else if (BLOCKS.contains(tag)) {
            out.append("</div>");
        } else if (tag.equals("a")) {
            boolean link = linkTarget(element) != null;
            out.append(link ? "</a>" : "</span>");
        }
    }

    @Override
    public void visitText(TextNode text) {
        String value = text.getText();
        if (preDepth == 0) {
            value = value.replaceAll("\\s+", " ");
        }
        out.append(escape(value));
    }

    /** Абсолютна адреса посилання; службові адреси браузера (about:...) лишаються як є. */
    private String linkTarget(ElementNode element) {
        String raw = element.getAttribute("href");
        if (raw != null && raw.startsWith("about:")) {
            return raw;
        }
        return UrlUtils.resolve(baseUrl, raw);
    }

    private void appendImage(ElementNode element) {
        String src = UrlUtils.resolve(baseUrl, element.getAttribute("src"));
        ImageResource image = src == null ? null : images.get(src);
        if (image != null && image.getImage() != null) {
            int width = image.getImage().getWidth();
            int height = image.getImage().getHeight();
            if (width > MAX_IMAGE_WIDTH) {
                height = Math.max(1, height * MAX_IMAGE_WIDTH / width);
                width = MAX_IMAGE_WIDTH;
            }
            out.append("<img src=\"").append(escape(src)).append("\" width=\"").append(width)
                    .append("\" height=\"").append(height).append("\">");
        } else {
            String alt = element.getAttribute("alt");
            out.append("<i>[зображення").append(alt == null || alt.isBlank() ? "" : ": " + escape(alt))
                    .append("]</i>");
        }
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
