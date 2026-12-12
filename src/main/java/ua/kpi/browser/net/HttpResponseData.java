package ua.kpi.browser.net;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Відповідь сервера в зручному для браузера вигляді.
 * Назви заголовків зберігаються в нижньому регістрі.
 */
public record HttpResponseData(String url, int status, Map<String, String> headers, byte[] body, Source source) {

    private static final Pattern CHARSET = Pattern.compile("charset\\s*=\\s*[\"']?([\\w.:-]+)", Pattern.CASE_INSENSITIVE);

    public String header(String name) {
        return headers.get(name.toLowerCase(Locale.ROOT));
    }

    /** MIME-тип без параметрів, наприклад text/html. */
    public String contentType() {
        String value = header("content-type");
        if (value == null) {
            return "";
        }
        int semicolon = value.indexOf(';');
        return (semicolon < 0 ? value : value.substring(0, semicolon)).trim().toLowerCase(Locale.ROOT);
    }

    /** Тіло як текст: кодування беремо із заголовка, далі з meta-тегу, інакше UTF-8. */
    public String text() {
        Charset charset = charsetFrom(header("content-type"));
        if (charset == null) {
            // Перші байти документа читаємо як Latin-1 лише для пошуку оголошення кодування.
            String head = new String(body, 0, Math.min(body.length, 2048), StandardCharsets.ISO_8859_1);
            charset = charsetFrom(head);
        }
        return new String(body, charset == null ? StandardCharsets.UTF_8 : charset);
    }

    private static Charset charsetFrom(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = CHARSET.matcher(text);
        if (m.find()) {
            try {
                return Charset.forName(m.group(1));
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }
}
