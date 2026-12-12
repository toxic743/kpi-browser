package ua.kpi.browser.ui;

import ua.kpi.browser.dom.CommentNode;
import ua.kpi.browser.dom.DocumentNode;
import ua.kpi.browser.dom.ElementNode;
import ua.kpi.browser.dom.Node;
import ua.kpi.browser.dom.TextNode;

import java.util.Map;

/** Текстові подання вузлів документа для дерева структури. */
final class NodeLabels {

    private static final int MAX_TEXT = 70;

    private NodeLabels() {
    }

    /** Короткий підпис вузла в дереві. */
    static String shortLabel(Node node) {
        if (node instanceof DocumentNode document) {
            return document.getDoctype().isEmpty() ? "#document" : "#document  <!" + document.getDoctype() + ">";
        }
        if (node instanceof ElementNode element) {
            StringBuilder sb = new StringBuilder("<").append(element.getTagName());
            for (String key : new String[]{"id", "class", "href", "src", "rel", "name"}) {
                String value = element.getAttribute(key);
                if (value != null) {
                    sb.append(' ').append(key).append("=\"").append(shorten(value, 40)).append('"');
                }
            }
            return sb.append('>').toString();
        }
        if (node instanceof TextNode text) {
            return "\"" + shorten(text.getText().trim().replaceAll("\\s+", " "), MAX_TEXT) + "\"";
        }
        if (node instanceof CommentNode comment) {
            return "<!-- " + shorten(comment.getText(), MAX_TEXT) + " -->";
        }
        return String.valueOf(node);
    }

    /** Докладний опис вузла для панелі властивостей. */
    static String details(Node node) {
        StringBuilder sb = new StringBuilder();
        if (node instanceof DocumentNode document) {
            sb.append("Документ\nАдреса: ").append(document.getUrl())
                    .append("\nDOCTYPE: ").append(document.getDoctype().isEmpty() ? "не вказано" : document.getDoctype())
                    .append("\nДочірніх вузлів: ").append(document.getChildren().size());
        } else if (node instanceof ElementNode element) {
            sb.append("Елемент <").append(element.getTagName()).append(">\n")
                    .append("Шлях: ").append(path(element)).append('\n')
                    .append("Глибина: ").append(element.depth()).append('\n')
                    .append("Дочірніх вузлів: ").append(element.getChildren().size()).append("\n\nАтрибути:\n");
            if (element.getAttributes().isEmpty()) {
                sb.append("  (немає)\n");
            }
            for (Map.Entry<String, String> attribute : element.getAttributes().entrySet()) {
                sb.append("  ").append(attribute.getKey()).append(" = \"").append(attribute.getValue()).append("\"\n");
            }
            String text = element.textContent().trim();
            if (!text.isEmpty()) {
                sb.append("\nТекстовий вміст:\n").append(shorten(text, 2000));
            }
        } else if (node instanceof TextNode text) {
            sb.append("Текстовий вузол\nГлибина: ").append(text.depth()).append("\n\n").append(text.getText());
        } else if (node instanceof CommentNode comment) {
            sb.append("Коментар\nГлибина: ").append(comment.depth()).append("\n\n").append(comment.getText());
        }
        return sb.toString();
    }

    private static String path(ElementNode element) {
        StringBuilder sb = new StringBuilder(element.getTagName());
        for (Node p = element.getParent(); p instanceof ElementNode parent; p = parent.getParent()) {
            sb.insert(0, parent.getTagName() + " > ");
        }
        return sb.toString();
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
