package ua.kpi.browser.visitor;

import ua.kpi.browser.dom.CommentNode;
import ua.kpi.browser.dom.ElementNode;
import ua.kpi.browser.dom.NodeVisitor;
import ua.kpi.browser.dom.TextNode;

import java.util.Map;
import java.util.TreeMap;

/** Відвідувач, що рахує статистику документа й знаходить його заголовок. */
public class StatisticsVisitor implements NodeVisitor {

    private int elements;
    private int textNodes;
    private int comments;
    private int links;
    private int depth;
    private int maxDepth;
    private String title = "";
    private final Map<String, Integer> tagCounts = new TreeMap<>();

    @Override
    public boolean enterElement(ElementNode element) {
        elements++;
        depth++;
        maxDepth = Math.max(maxDepth, depth);
        tagCounts.merge(element.getTagName(), 1, Integer::sum);
        if (element.getTagName().equals("a") && element.hasAttribute("href")) {
            links++;
        }
        if (element.getTagName().equals("title") && title.isEmpty()) {
            title = element.textContent().trim().replaceAll("\\s+", " ");
        }
        return true;
    }

    @Override
    public void leaveElement(ElementNode element) {
        depth--;
    }

    @Override
    public void visitText(TextNode text) {
        textNodes++;
    }

    @Override
    public void visitComment(CommentNode comment) {
        comments++;
    }

    public int getElements() {
        return elements;
    }

    public int getTextNodes() {
        return textNodes;
    }

    public int getComments() {
        return comments;
    }

    public int getLinks() {
        return links;
    }

    public int getMaxDepth() {
        return maxDepth;
    }

    public String getTitle() {
        return title;
    }

    public Map<String, Integer> getTagCounts() {
        return tagCounts;
    }

    public String summary() {
        return "елементів: " + elements + ", текстових вузлів: " + textNodes + ", коментарів: " + comments
                + ", посилань: " + links + ", найбільша вкладеність: " + maxDepth;
    }
}
