package ua.kpi.browser.dom;

/** Корінь дерева: HTML-документ цілком. */
public class DocumentNode extends ContainerNode {

    private final String url;
    private String doctype = "";

    public DocumentNode(String url) {
        this.url = url;
    }

    public String getUrl() {
        return url;
    }

    public String getDoctype() {
        return doctype;
    }

    public void setDoctype(String doctype) {
        this.doctype = doctype;
    }

    @Override
    public void accept(NodeVisitor visitor) {
        visitor.visitDocument(this);
        acceptChildren(visitor);
    }
}
