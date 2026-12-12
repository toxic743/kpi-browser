package ua.kpi.browser.dom;

/** Текстовий вузол. */
public class TextNode extends Node {

    private final String text;

    public TextNode(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }

    @Override
    public void accept(NodeVisitor visitor) {
        visitor.visitText(this);
    }
}
