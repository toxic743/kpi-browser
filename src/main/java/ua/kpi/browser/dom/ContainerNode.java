package ua.kpi.browser.dom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Вузол, що може містити дочірні вузли (документ або елемент). */
public abstract class ContainerNode extends Node {

    private final List<Node> children = new ArrayList<>();

    public void appendChild(Node child) {
        child.setParent(this);
        children.add(child);
    }

    public List<Node> getChildren() {
        return Collections.unmodifiableList(children);
    }

    protected void acceptChildren(NodeVisitor visitor) {
        for (Node child : children) {
            child.accept(visitor);
        }
    }

    /** Увесь текст піддерева, склеєний у порядку обходу. */
    public String textContent() {
        StringBuilder sb = new StringBuilder();
        collectText(this, sb);
        return sb.toString();
    }

    private static void collectText(ContainerNode node, StringBuilder sb) {
        for (Node child : node.children) {
            if (child instanceof TextNode text) {
                sb.append(text.getText());
            } else if (child instanceof ContainerNode container) {
                collectText(container, sb);
            }
        }
    }
}
