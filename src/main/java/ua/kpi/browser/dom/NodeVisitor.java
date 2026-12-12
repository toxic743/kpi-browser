package ua.kpi.browser.dom;

/**
 * Відвідувач дерева документа (патерн Visitor).
 * Нова операція над деревом = новий клас-відвідувач; класи вузлів не змінюються.
 * Методи мають реалізацію за замовчуванням, тож відвідувач перевизначає лише потрібне.
 */
public interface NodeVisitor {

    default void visitDocument(DocumentNode document) {
    }

    /**
     * Викликається перед обходом дочірніх вузлів елемента.
     *
     * @return false, якщо піддерево елемента обходити не треба
     */
    default boolean enterElement(ElementNode element) {
        return true;
    }

    /** Викликається після обходу піддерева елемента (або одразу, якщо обхід пропущено). */
    default void leaveElement(ElementNode element) {
    }

    default void visitText(TextNode text) {
    }

    default void visitComment(CommentNode comment) {
    }
}
