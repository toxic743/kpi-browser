package ua.kpi.browser.core;

import java.util.ArrayList;
import java.util.List;

/** Стек переходів поточного сеансу для кнопок «Назад» і «Вперед». */
public class NavigationHistory {

    private final List<String> entries = new ArrayList<>();
    private int index = -1;

    /** Новий перехід відкидає все, що було «попереду». */
    public void visit(String url) {
        if (index >= 0 && entries.get(index).equals(url)) {
            return;
        }
        while (entries.size() > index + 1) {
            entries.remove(entries.size() - 1);
        }
        entries.add(url);
        index = entries.size() - 1;
    }

    public boolean canGoBack() {
        return index > 0;
    }

    public boolean canGoForward() {
        return index < entries.size() - 1;
    }

    public String back() {
        return entries.get(--index);
    }

    public String forward() {
        return entries.get(++index);
    }

    public String current() {
        return index < 0 ? null : entries.get(index);
    }
}
