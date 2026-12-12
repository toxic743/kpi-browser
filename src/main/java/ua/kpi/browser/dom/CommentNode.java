package ua.kpi.browser.dom;

/** HTML-коментар. */
public class CommentNode extends Node {

    private final String text;

    public CommentNode(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }

    @Override
    public void accept(NodeVisitor visitor) {
        visitor.visitComment(this);
    }
}
