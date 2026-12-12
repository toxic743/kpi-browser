package ua.kpi.browser.visitor;

import ua.kpi.browser.dom.CommentNode;
import ua.kpi.browser.dom.DocumentNode;
import ua.kpi.browser.dom.ElementNode;
import ua.kpi.browser.dom.NodeVisitor;
import ua.kpi.browser.dom.TextNode;

import javax.swing.tree.DefaultMutableTreeNode;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Відвідувач, що будує з дерева документа модель для компонента JTree.
 * У кожному вузлі моделі лежить відповідний вузол документа.
 */
public class TreeBuilderVisitor implements NodeVisitor {

    private final Deque<DefaultMutableTreeNode> stack = new ArrayDeque<>();
    private DefaultMutableTreeNode root;

    public DefaultMutableTreeNode getRoot() {
        return root;
    }

    @Override
    public void visitDocument(DocumentNode document) {
        root = new DefaultMutableTreeNode(document);
        stack.clear();
        stack.push(root);
    }

    @Override
    public boolean enterElement(ElementNode element) {
        DefaultMutableTreeNode node = new DefaultMutableTreeNode(element);
        stack.peek().add(node);
        stack.push(node);
        return true;
    }

    @Override
    public void leaveElement(ElementNode element) {
        stack.pop();
    }

    @Override
    public void visitText(TextNode text) {
        stack.peek().add(new DefaultMutableTreeNode(text));
    }

    @Override
    public void visitComment(CommentNode comment) {
        stack.peek().add(new DefaultMutableTreeNode(comment));
    }
}
