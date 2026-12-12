package ua.kpi.browser.dom;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** HTML-елемент: тег з атрибутами та дочірніми вузлами. */
public class ElementNode extends ContainerNode {

    private final String tagName;
    private final Map<String, String> attributes;

    public ElementNode(String tagName, Map<String, String> attributes) {
        this.tagName = tagName;
        this.attributes = new LinkedHashMap<>(attributes);
    }

    public String getTagName() {
        return tagName;
    }

    public Map<String, String> getAttributes() {
        return Collections.unmodifiableMap(attributes);
    }

    public String getAttribute(String name) {
        return attributes.get(name);
    }

    public boolean hasAttribute(String name) {
        return attributes.containsKey(name);
    }

    @Override
    public void accept(NodeVisitor visitor) {
        // Відвідувач може відмовитися від обходу піддерева (наприклад, <script>).
        if (visitor.enterElement(this)) {
            acceptChildren(visitor);
        }
        visitor.leaveElement(this);
    }
}
