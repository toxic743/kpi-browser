package ua.kpi.browser.dom;

/**
 * Базовий вузол дерева HTML-документа.
 * Елемент структури, яку обходять відвідувачі (патерн Visitor).
 */
public abstract class Node {

    private ContainerNode parent;

    public ContainerNode getParent() {
        return parent;
    }

    void setParent(ContainerNode parent) {
        this.parent = parent;
    }

    /** Глибина вузла в дереві: документ має глибину 0. */
    public int depth() {
        int depth = 0;
        for (ContainerNode p = parent; p != null; p = p.getParent()) {
            depth++;
        }
        return depth;
    }

    /** Подвійна диспетчеризація: вузол сам викликає потрібний метод відвідувача. */
    public abstract void accept(NodeVisitor visitor);
}
