package ua.kpi.browser.chain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Стан одного переходу: з якої адреси почали та які перенаправлення вже пройшли. */
public class NavigationContext {

    /** Після стількох перенаправлень поспіль перехід зупиняється. */
    public static final int MAX_REDIRECTS = 10;

    private final String requestedUrl;
    private final List<String> hops = new ArrayList<>();

    public NavigationContext(String requestedUrl) {
        this.requestedUrl = requestedUrl;
    }

    public String getRequestedUrl() {
        return requestedUrl;
    }

    public void addHop(String description) {
        hops.add(description);
    }

    public int getRedirectCount() {
        return hops.size();
    }

    public List<String> getHops() {
        return Collections.unmodifiableList(hops);
    }
}
