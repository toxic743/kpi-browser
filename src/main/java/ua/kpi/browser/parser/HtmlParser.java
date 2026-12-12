package ua.kpi.browser.parser;

import ua.kpi.browser.dom.CommentNode;
import ua.kpi.browser.dom.ContainerNode;
import ua.kpi.browser.dom.DocumentNode;
import ua.kpi.browser.dom.ElementNode;
import ua.kpi.browser.dom.TextNode;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Толерантний до помилок парсер HTML: перетворює текст сторінки на дерево вузлів.
 * Не зупиняється на незакритих чи зайвих тегах, а відновлюється так,
 * як це роблять браузери в найпоширеніших випадках.
 */
public class HtmlParser {

    /** Елементи без вмісту й закривального тегу. */
    private static final Set<String> VOID_ELEMENTS = Set.of(
            "area", "base", "br", "col", "embed", "hr", "img", "input",
            "link", "meta", "param", "source", "track", "wbr");

    /** Елементи, вміст яких не розбирається як розмітка. */
    private static final Set<String> RAW_TEXT_ELEMENTS = Set.of("script", "style");

    /** Блокові елементи, поява яких неявно закриває відкритий абзац. */
    private static final Set<String> CLOSES_PARAGRAPH = Set.of(
            "p", "div", "ul", "ol", "dl", "table", "pre", "blockquote", "form", "hr",
            "h1", "h2", "h3", "h4", "h5", "h6", "section", "article", "header",
            "footer", "nav", "main", "aside", "address", "fieldset", "figure");

    /** Які відкриті елементи неявно закриває поява нового тегу. */
    private static final Map<String, Set<String>> IMPLIED_END = new HashMap<>();

    static {
        IMPLIED_END.put("li", Set.of("li"));
        IMPLIED_END.put("dt", Set.of("dt", "dd"));
        IMPLIED_END.put("dd", Set.of("dt", "dd"));
        IMPLIED_END.put("option", Set.of("option"));
        IMPLIED_END.put("td", Set.of("td", "th"));
        IMPLIED_END.put("th", Set.of("td", "th"));
        IMPLIED_END.put("tr", Set.of("tr", "td", "th"));
        Set<String> section = Set.of("tr", "td", "th", "thead", "tbody", "tfoot");
        IMPLIED_END.put("thead", section);
        IMPLIED_END.put("tbody", section);
        IMPLIED_END.put("tfoot", section);
        for (String tag : CLOSES_PARAGRAPH) {
            IMPLIED_END.put(tag, Set.of("p"));
        }
    }

    /** Захист від переповнення стеку на патологічно вкладених документах. */
    private static final int MAX_DEPTH = 300;

    private String src;
    private int pos;
    private Deque<ContainerNode> stack;
    private final StringBuilder text = new StringBuilder();

    public DocumentNode parse(String html, String url) {
        src = html == null ? "" : html;
        pos = 0;
        text.setLength(0);
        DocumentNode document = new DocumentNode(url);
        stack = new ArrayDeque<>();
        stack.push(document);

        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '<') {
                if (src.startsWith("<!--", pos)) {
                    flushText();
                    parseComment();
                    continue;
                }
                if (src.regionMatches(true, pos, "<!doctype", 0, 9)) {
                    flushText();
                    parseDoctype(document);
                    continue;
                }
                if (src.startsWith("</", pos) && isNameStart(pos + 2)) {
                    flushText();
                    parseEndTag();
                    continue;
                }
                if (isNameStart(pos + 1)) {
                    flushText();
                    parseStartTag();
                    continue;
                }
                if (src.startsWith("<!", pos) || src.startsWith("<?", pos)) {
                    flushText();
                    skipPast('>');
                    continue;
                }
            }
            text.append(c);
            pos++;
        }
        flushText();
        return document;
    }

    private boolean isNameStart(int index) {
        return index < src.length() && Character.isLetter(src.charAt(index));
    }

    private void flushText() {
        String value = text.toString();
        text.setLength(0);
        if (value.isEmpty()) {
            return;
        }
        if (value.isBlank()) {
            // Пробіл між двома тегами в одному рядку («<b>а</b> <i>б</i>») значущий — його зберігаємо.
            // Пробіли з переносом рядка — це відступи у вихідному коді, у дереві вони зайві.
            if (value.indexOf('\n') >= 0 || !(stack.peek() instanceof ElementNode)) {
                return;
            }
            value = " ";
        }
        stack.peek().appendChild(new TextNode(decodeEntities(value)));
    }

    private void skipPast(char target) {
        int end = src.indexOf(target, pos);
        pos = end < 0 ? src.length() : end + 1;
    }

    private void parseComment() {
        int end = src.indexOf("-->", pos + 4);
        String body = end < 0 ? src.substring(pos + 4) : src.substring(pos + 4, end);
        stack.peek().appendChild(new CommentNode(body.trim()));
        pos = end < 0 ? src.length() : end + 3;
    }

    private void parseDoctype(DocumentNode document) {
        int end = src.indexOf('>', pos);
        if (end < 0) {
            end = src.length();
        }
        document.setDoctype(src.substring(pos + 2, end).trim());
        pos = Math.min(end + 1, src.length());
    }

    private String readName() {
        int start = pos;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == ':') {
                pos++;
            } else {
                break;
            }
        }
        return src.substring(start, pos).toLowerCase(Locale.ROOT);
    }

    private void skipWhitespace() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
            pos++;
        }
    }

    private void parseEndTag() {
        pos += 2;
        String name = readName();
        skipPast('>');
        // Закриваємо елемент, лише якщо він справді відкритий; зайвий тег ігноруємо.
        boolean open = false;
        for (ContainerNode node : stack) {
            if (node instanceof ElementNode el && el.getTagName().equals(name)) {
                open = true;
                break;
            }
        }
        if (!open) {
            return;
        }
        while (stack.size() > 1) {
            ElementNode top = (ElementNode) stack.pop();
            if (top.getTagName().equals(name)) {
                break;
            }
        }
    }

    private void parseStartTag() {
        pos++;
        String name = readName();
        Map<String, String> attributes = new LinkedHashMap<>();
        boolean selfClosing = false;

        while (pos < src.length()) {
            skipWhitespace();
            if (pos >= src.length()) {
                break;
            }
            char c = src.charAt(pos);
            if (c == '>') {
                pos++;
                break;
            }
            if (c == '/') {
                pos++;
                if (pos < src.length() && src.charAt(pos) == '>') {
                    selfClosing = true;
                    pos++;
                    break;
                }
                continue;
            }
            int start = pos;
            while (pos < src.length()) {
                char a = src.charAt(pos);
                if (Character.isWhitespace(a) || a == '=' || a == '>' || a == '/') {
                    break;
                }
                pos++;
            }
            if (pos == start) {
                pos++;
                continue;
            }
            String attrName = src.substring(start, pos).toLowerCase(Locale.ROOT);
            String value = "";
            skipWhitespace();
            if (pos < src.length() && src.charAt(pos) == '=') {
                pos++;
                skipWhitespace();
                value = readAttributeValue();
            }
            attributes.putIfAbsent(attrName, decodeEntities(value));
        }

        // Неявне закриття: <li> закриває попередній <li>, блоковий елемент — відкритий <p> тощо.
        Set<String> implied = IMPLIED_END.get(name);
        if (implied != null) {
            while (stack.peek() instanceof ElementNode top && implied.contains(top.getTagName())) {
                stack.pop();
            }
        }

        ElementNode element = new ElementNode(name, attributes);
        stack.peek().appendChild(element);

        if (RAW_TEXT_ELEMENTS.contains(name)) {
            if (!selfClosing) {
                readRawText(element, name);
            }
            return;
        }
        if (!selfClosing && !VOID_ELEMENTS.contains(name) && stack.size() < MAX_DEPTH) {
            stack.push(element);
        }
    }

    private String readAttributeValue() {
        if (pos >= src.length()) {
            return "";
        }
        char quote = src.charAt(pos);
        if (quote == '"' || quote == '\'') {
            int end = src.indexOf(quote, pos + 1);
            if (end < 0) {
                end = src.length();
            }
            String value = src.substring(pos + 1, end);
            pos = Math.min(end + 1, src.length());
            return value;
        }
        int start = pos;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (Character.isWhitespace(c) || c == '>') {
                break;
            }
            pos++;
        }
        return src.substring(start, pos);
    }

    /** Вміст script/style читається «як є» до відповідного закривального тегу. */
    private void readRawText(ElementNode element, String name) {
        String closing = "</" + name;
        int end = indexOfIgnoreCase(closing, pos);
        String body = end < 0 ? src.substring(pos) : src.substring(pos, end);
        if (!body.isBlank()) {
            element.appendChild(new TextNode(body));
        }
        if (end < 0) {
            pos = src.length();
        } else {
            pos = end;
            skipPast('>');
        }
    }

    private int indexOfIgnoreCase(String needle, int from) {
        int limit = src.length() - needle.length();
        for (int i = from; i <= limit; i++) {
            if (src.regionMatches(true, i, needle, 0, needle.length())) {
                return i;
            }
        }
        return -1;
    }

    private static final Map<String, String> ENTITIES = Map.ofEntries(
            Map.entry("amp", "&"), Map.entry("lt", "<"), Map.entry("gt", ">"),
            Map.entry("quot", "\""), Map.entry("apos", "'"), Map.entry("nbsp", " "),
            Map.entry("copy", "©"), Map.entry("reg", "®"), Map.entry("trade", "™"),
            Map.entry("mdash", "—"), Map.entry("ndash", "–"), Map.entry("hellip", "…"),
            Map.entry("laquo", "«"), Map.entry("raquo", "»"), Map.entry("middot", "·"),
            Map.entry("bull", "•"), Map.entry("rarr", "→"), Map.entry("larr", "←"),
            Map.entry("times", "×"), Map.entry("euro", "€"));

    /** Замінює символьні посилання (&amp;amp;, &amp;#169;, &amp;#xA9;) на відповідні символи. */
    static String decodeEntities(String s) {
        if (s.indexOf('&') < 0) {
            return s;
        }
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            int semi = c == '&' ? s.indexOf(';', i) : -1;
            if (semi > i + 1 && semi - i <= 10) {
                String ref = s.substring(i + 1, semi);
                String replacement = resolveEntity(ref);
                if (replacement != null) {
                    out.append(replacement);
                    i = semi + 1;
                    continue;
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static String resolveEntity(String ref) {
        if (ref.startsWith("#")) {
            try {
                boolean hex = ref.length() > 1 && (ref.charAt(1) == 'x' || ref.charAt(1) == 'X');
                int code = hex ? Integer.parseInt(ref.substring(2), 16) : Integer.parseInt(ref.substring(1));
                return Character.isValidCodePoint(code) ? new String(Character.toChars(code)) : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return ENTITIES.get(ref);
    }
}
