package ua.kpi.browser.util;

import java.net.URI;
import java.util.Locale;

/** Допоміжні операції з адресами. */
public final class UrlUtils {

    private UrlUtils() {
    }

    /** Приводить введене користувачем до повної адреси: додає схему, прибирає пробіли. */
    public static String normalize(String input) {
        String url = input == null ? "" : input.trim();
        if (url.isEmpty()) {
            return "about:home";
        }
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("about:")) {
            return url;
        }
        // Локальні адреси зазвичай не мають TLS, решту відкриваємо через HTTPS.
        boolean local = lower.startsWith("localhost") || lower.startsWith("127.")
                || lower.startsWith("192.168.") || lower.startsWith("10.") || lower.startsWith("[");
        return (local ? "http://" : "https://") + url;
    }

    /**
     * Перетворює посилання зі сторінки на абсолютну адресу.
     *
     * @return абсолютна http(s)-адреса або null, якщо посилання не веде на веб-ресурс
     */
    public static String resolve(String base, String reference) {
        if (reference == null) {
            return null;
        }
        String ref = reference.trim().replace(" ", "%20");
        if (ref.isEmpty() || ref.startsWith("#")) {
            return null;
        }
        try {
            URI resolved = new URI(base).resolve(ref);
            String scheme = resolved.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
                return null;
            }
            return resolved.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** Адреса без фрагмента (#...): саме вона є ключем кешу. */
    public static String stripFragment(String url) {
        int hash = url.indexOf('#');
        return hash < 0 ? url : url.substring(0, hash);
    }
}
