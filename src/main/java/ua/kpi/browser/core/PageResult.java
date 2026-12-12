package ua.kpi.browser.core;

import ua.kpi.browser.dom.DocumentNode;
import ua.kpi.browser.net.Source;
import ua.kpi.browser.resource.Resource;
import ua.kpi.browser.resource.ResourceType;
import ua.kpi.browser.visitor.StatisticsVisitor;

import java.util.List;

/**
 * Усе, що браузер знає про відкриту сторінку.
 *
 * @param requestedUrl адреса, яку ввів користувач (після нормалізації)
 * @param finalUrl     адреса після всіх перенаправлень
 * @param statusCode   код останньої відповіді; 0, якщо відповіді не було
 * @param html         код документа, що показується (сторінка сайту або службова сторінка)
 */
public record PageResult(String requestedUrl, String finalUrl, int statusCode, Source source, String html,
                         DocumentNode document, StatisticsVisitor statistics, List<Resource> resources,
                         List<NetworkLogEntry> log, List<String> redirects, long durationMillis) {

    public String title() {
        return statistics.getTitle().isEmpty() ? finalUrl : statistics.getTitle();
    }

    public List<Resource> resourcesOf(ResourceType type) {
        return resources.stream().filter(r -> r.getType() == type).toList();
    }
}
