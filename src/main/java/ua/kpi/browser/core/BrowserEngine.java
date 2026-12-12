package ua.kpi.browser.core;

import ua.kpi.browser.chain.FallbackHandler;
import ua.kpi.browser.chain.GatewayErrorHandler;
import ua.kpi.browser.chain.HandlingResult;
import ua.kpi.browser.chain.NavigationContext;
import ua.kpi.browser.chain.NotFoundHandler;
import ua.kpi.browser.chain.RedirectHandler;
import ua.kpi.browser.chain.ResponseHandler;
import ua.kpi.browser.chain.SuccessHandler;
import ua.kpi.browser.dom.DocumentNode;
import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.net.ResourceLoader;
import ua.kpi.browser.net.Source;
import ua.kpi.browser.pages.HomePage;
import ua.kpi.browser.pages.NetworkErrorPage;
import ua.kpi.browser.parser.HtmlParser;
import ua.kpi.browser.resource.ImageCreator;
import ua.kpi.browser.resource.Resource;
import ua.kpi.browser.resource.ResourceCreator;
import ua.kpi.browser.resource.ResourceReference;
import ua.kpi.browser.resource.ResourceType;
import ua.kpi.browser.resource.ScriptCreator;
import ua.kpi.browser.resource.StylesheetCreator;
import ua.kpi.browser.storage.ResourceRecord;
import ua.kpi.browser.storage.Storage;
import ua.kpi.browser.util.UrlUtils;
import ua.kpi.browser.visitor.ResourceCollectorVisitor;
import ua.kpi.browser.visitor.StatisticsVisitor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;

/**
 * Ядро браузера: за адресою повертає повністю підготовлену сторінку.
 * Від графічного інтерфейсу не залежить, тому перевіряється автоматичними тестами.
 */
public class BrowserEngine {

    public static final String HOME_URL = "about:home";
    /** Обмеження на кількість ресурсів однієї сторінки. */
    private static final int MAX_RESOURCES = 150;

    private final ResourceLoader loader;
    private final Storage storage;
    private final ResponseHandler chain;
    private final Map<ResourceType, ResourceCreator> creators = new EnumMap<>(ResourceType.class);
    private final ExecutorService pool = Executors.newFixedThreadPool(6, runnable -> {
        Thread thread = new Thread(runnable, "resource-loader");
        thread.setDaemon(true);
        return thread;
    });
    private int demoPort = 8080;
    private BooleanSupplier demoRunning = () -> false;

    public BrowserEngine(ResourceLoader loader, Storage storage) {
        this.loader = loader;
        this.storage = storage;

        // Порядок ланок: від найчастішого випадку до загального.
        chain = new SuccessHandler();
        chain.linkWith(new RedirectHandler())
                .linkWith(new NotFoundHandler())
                .linkWith(new GatewayErrorHandler())
                .linkWith(new FallbackHandler());

        creators.put(ResourceType.STYLESHEET, new StylesheetCreator());
        creators.put(ResourceType.SCRIPT, new ScriptCreator());
        creators.put(ResourceType.IMAGE, new ImageCreator());
    }

    public void setDemoPort(int demoPort) {
        this.demoPort = demoPort;
    }

    /** Звідки ядро дізнається, чи запущено демо-сервер (для стартової сторінки й підказок). */
    public void setDemoStatus(BooleanSupplier demoRunning) {
        this.demoRunning = demoRunning;
    }

    public int getDemoPort() {
        return demoPort;
    }

    /**
     * Відкриває сторінку: запит, обробка коду відповіді, перенаправлення,
     * розбір документа, завантаження ресурсів, запис у журнал відвідувань.
     *
     * @param forceReload true — не брати сторінку з кешу
     */
    public PageResult navigate(String input, boolean forceReload) {
        long started = System.currentTimeMillis();
        String requested = UrlUtils.normalize(input);
        List<NetworkLogEntry> log = Collections.synchronizedList(new ArrayList<>());
        NavigationContext context = new NavigationContext(requested);

        String current = requested;
        String html;
        int status = 0;
        Source source = Source.INTERNAL;
        boolean internal = requested.startsWith("about:");

        if (internal) {
            html = HomePage.render(demoPort, demoRunning.getAsBoolean());
            status = 200;
        } else {
            while (true) {
                HttpResponseData response;
                try {
                    if (forceReload) {
                        loader.invalidate(current);
                    }
                    response = loader.load(current);
                } catch (IOException e) {
                    log.add(NetworkLogEntry.failure(current, e.getMessage()));
                    boolean demoAddress = current.startsWith("http://localhost:" + demoPort + "/")
                            || current.equals("http://localhost:" + demoPort);
                    html = new NetworkErrorPage(e.getMessage(), demoAddress && !demoRunning.getAsBoolean())
                            .render(current);
                    status = 0;
                    source = Source.INTERNAL;
                    break;
                }
                status = response.status();
                source = response.source();
                HandlingResult result = chain.handle(response, context);
                if (result.isRedirect()) {
                    log.add(NetworkLogEntry.of(response, "перенаправлення → " + result.getRedirectUrl()));
                    current = result.getRedirectUrl();
                    continue;
                }
                log.add(NetworkLogEntry.of(response, "документ; обробник: " + result.getHandlerName()));
                html = result.getHtml();
                break;
            }
        }

        DocumentNode document = new HtmlParser().parse(html, current);

        ResourceCollectorVisitor collector = new ResourceCollectorVisitor(current);
        document.accept(collector);
        List<Resource> resources = loadResources(collector.getReferences(), log);

        StatisticsVisitor statistics = new StatisticsVisitor();
        document.accept(statistics);

        if (!internal) {
            List<ResourceRecord> records = resources.stream()
                    .map(r -> new ResourceRecord(r.getType().name(), r.getLabel(), r.getStatusCode(), r.getSize()))
                    .toList();
            String title = statistics.getTitle().isEmpty() ? current : statistics.getTitle();
            try {
                storage.addVisit(current, title, status, records);
            } catch (RuntimeException e) {
                // Журнал відвідувань — допоміжна функція: без нього сторінка однаково показується.
                log.add(NetworkLogEntry.failure(current, "запис в історію не вдався: " + e.getMessage()));
            }
        }

        return new PageResult(requested, current, status, source, html, document, statistics, resources,
                new ArrayList<>(log), context.getHops(), System.currentTimeMillis() - started);
    }

    /** Ресурси завантажуються паралельно; порядок у результаті відповідає порядку в документі. */
    private List<Resource> loadResources(List<ResourceReference> references, List<NetworkLogEntry> log) {
        List<ResourceReference> limited = references.size() > MAX_RESOURCES
                ? references.subList(0, MAX_RESOURCES) : references;
        List<Future<Resource>> futures = new ArrayList<>();
        for (ResourceReference reference : limited) {
            ResourceCreator creator = creators.get(reference.type());
            futures.add(pool.submit(() -> creator.load(reference, loader, log)));
        }
        List<Resource> resources = new ArrayList<>();
        for (Future<Resource> future : futures) {
            try {
                resources.add(future.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                // Збій одного ресурсу не повинен зривати показ сторінки.
                log.add(NetworkLogEntry.failure("", "ресурс не завантажено: " + e.getMessage()));
            }
        }
        return resources;
    }

    public void shutdown() {
        pool.shutdownNow();
    }
}
