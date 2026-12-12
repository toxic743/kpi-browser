package ua.kpi.browser;

import org.junit.Test;
import ua.kpi.browser.chain.FallbackHandler;
import ua.kpi.browser.chain.GatewayErrorHandler;
import ua.kpi.browser.chain.HandlingResult;
import ua.kpi.browser.chain.NavigationContext;
import ua.kpi.browser.chain.NotFoundHandler;
import ua.kpi.browser.chain.RedirectHandler;
import ua.kpi.browser.chain.ResponseHandler;
import ua.kpi.browser.chain.SuccessHandler;
import ua.kpi.browser.core.BrowserEngine;
import ua.kpi.browser.core.PageResult;
import ua.kpi.browser.demo.DemoServer;
import ua.kpi.browser.dom.DocumentNode;
import ua.kpi.browser.net.CachingResourceLoaderProxy;
import ua.kpi.browser.net.HttpResourceLoader;
import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.net.Source;
import ua.kpi.browser.p2p.PeerNode;
import ua.kpi.browser.parser.HtmlParser;
import ua.kpi.browser.resource.ResourceType;
import ua.kpi.browser.storage.CacheEntry;
import ua.kpi.browser.storage.InMemoryStorage;
import ua.kpi.browser.storage.PeerAddress;
import ua.kpi.browser.storage.ResourceRecord;
import ua.kpi.browser.storage.Storage;
import ua.kpi.browser.storage.StorageException;
import ua.kpi.browser.visitor.ResourceCollectorVisitor;
import ua.kpi.browser.visitor.StatisticsVisitor;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Тести, що підтверджують нефункціональні вимоги:
 * стійкість до некоректних даних, надійність, розширюваність.
 */
public class RequirementsTest {

    // ------------------------------------------------------------ стійкість до некоректних даних

    /** Тисяча випадкових «документів» із уламків розмітки: парсер і відвідувачі не повинні падати. */
    @Test
    public void parserSurvivesRandomMarkup() {
        String[] pieces = {"<", ">", "</", "/>", "div", "p", "li", "ul", "table", "td", "script", "style",
                "<!--", "-->", "<!DOCTYPE", "\"", "'", "=", "&amp;", "&#x", "&#99999999;", ";", "&",
                " ", "\n", "текст", "href", "src", "<img", "<a", "<base href=", "</html>", "<?xml"};
        Random random = new Random(42);
        for (int doc = 0; doc < 1000; doc++) {
            StringBuilder html = new StringBuilder();
            int length = random.nextInt(300);
            for (int i = 0; i < length; i++) {
                html.append(pieces[random.nextInt(pieces.length)]);
            }
            DocumentNode document = new HtmlParser().parse(html.toString(), "http://site.test/");
            document.accept(new StatisticsVisitor());
            document.accept(new ResourceCollectorVisitor("http://site.test/"));
        }
    }

    /** Сто тисяч вкладених елементів не переповнюють стек: глибину дерева обмежено. */
    @Test
    public void parserLimitsNestingDepth() {
        String html = "<div>".repeat(100_000) + "дно" + "</div>".repeat(100_000);
        DocumentNode document = new HtmlParser().parse(html, "http://site.test/");
        StatisticsVisitor stats = new StatisticsVisitor();
        document.accept(stats);
        assertEquals(100_000, stats.getElements());
        assertTrue(stats.getMaxDepth() <= 300);
    }

    // ------------------------------------------------------------ розширюваність

    /** Окрема реакція на код 429 додається новим класом-ланкою, наявні обробники не змінюються. */
    @Test
    public void chainIsExtendedWithoutChangingExistingHandlers() {
        class TooManyRequestsHandler extends ResponseHandler {
            @Override
            protected boolean canHandle(HttpResponseData response) {
                return response.status() == 429;
            }

            @Override
            protected HandlingResult process(HttpResponseData response, NavigationContext context) {
                return HandlingResult.page("<h1>Зачекайте хвилину</h1>", name());
            }
        }
        ResponseHandler chain = new SuccessHandler();
        chain.linkWith(new RedirectHandler()).linkWith(new NotFoundHandler())
                .linkWith(new GatewayErrorHandler()).linkWith(new TooManyRequestsHandler())
                .linkWith(new FallbackHandler());

        HttpResponseData tooMany = new HttpResponseData("http://site.test/", 429, Map.of(),
                new byte[0], Source.NETWORK);
        HandlingResult result = chain.handle(tooMany, new NavigationContext("http://site.test/"));
        assertEquals("TooManyRequestsHandler", result.getHandlerName());
    }

    // ------------------------------------------------------------ надійність

    /** Сховище, у якому ламається кожна операція (наприклад, пошкоджений файл бази даних). */
    private static final class BrokenStorage extends InMemoryStorage {
        private static StorageException fail() {
            return new StorageException("база даних недоступна", null);
        }

        @Override
        public long addVisit(String url, String title, int statusCode, List<ResourceRecord> resources) {
            throw fail();
        }

        @Override
        public void putCache(CacheEntry entry) {
            throw fail();
        }

        @Override
        public Optional<CacheEntry> getCache(String url) {
            throw fail();
        }

        @Override
        public List<PeerAddress> peers() {
            throw fail();
        }

        @Override
        public void savePeer(PeerAddress peer) {
            throw fail();
        }
    }

    /** Відмова бази даних не заважає відкрити сторінку разом з усіма ресурсами. */
    @Test
    public void browserWorksWhenStorageFails() throws IOException {
        DemoServer server = new DemoServer();
        server.start(0);
        Storage storage = new BrokenStorage();
        PeerNode node = new PeerNode(storage);
        BrowserEngine engine = new BrowserEngine(
                new CachingResourceLoaderProxy(new HttpResourceLoader(), storage, node), storage);
        try {
            PageResult page = engine.navigate("http://localhost:" + server.getPort() + "/", false);
            assertEquals(200, page.statusCode());
            assertEquals(3, page.resourcesOf(ResourceType.IMAGE).size());
            assertTrue(page.log().stream().anyMatch(e -> e.note().contains("запис в історію не вдався")));
        } finally {
            server.stop();
            engine.shutdown();
            node.close();
        }
    }

    /** Вузол, що не відповідає, не «підвішує» пошук копії: таймаут з'єднання обмежений. */
    @Test
    public void unreachablePeerIsSkippedQuickly() throws IOException {
        int deadPort;
        try (ServerSocket probe = new ServerSocket(0)) {
            deadPort = probe.getLocalPort(); // порт, який щойно звільнився і ніким не слухається
        }
        Storage storage = new InMemoryStorage();
        storage.savePeer(new PeerAddress("127.0.0.1", deadPort));
        try (PeerNode node = new PeerNode(storage)) {
            long started = System.currentTimeMillis();
            assertFalse(node.requestFromPeers("http://site.test/").isPresent());
            assertTrue(System.currentTimeMillis() - started < 3000);
        }
    }

    // ------------------------------------------------------------ зручність

    /** Стартова сторінка пропонує ввімкнути демо-сервер, а помилка для його адреси пояснює причину. */
    @Test
    public void startPageOffersToStartDemoServer() throws IOException {
        int freePort;
        try (ServerSocket probe = new ServerSocket(0)) {
            freePort = probe.getLocalPort();
        }
        Storage storage = new InMemoryStorage();
        BrowserEngine engine = new BrowserEngine(
                new CachingResourceLoaderProxy(new HttpResourceLoader(), storage, url -> Optional.empty()), storage);
        engine.setDemoPort(freePort);
        try {
            PageResult home = engine.navigate("about:home", false);
            assertTrue(home.html().contains("about:start-demo"));
            PageResult dead = engine.navigate("http://localhost:" + freePort + "/", false);
            assertEquals(0, dead.statusCode());
            assertTrue(dead.html().contains("демо-сервер зараз вимкнено"));

            engine.setDemoStatus(() -> true);
            assertFalse(engine.navigate("about:home", false).html().contains("about:start-demo"));
        } finally {
            engine.shutdown();
        }
    }

    // ------------------------------------------------------------ коректність тексту

    /** Кодування береться із заголовка, а за його відсутності — з meta-тегу документа. */
    @Test
    public void textDecodingFollowsDeclaredCharset() {
        byte[] cp1251 = "<meta charset=\"windows-1251\"><p>Привіт</p>".getBytes(java.nio.charset.Charset.forName("windows-1251"));
        HttpResponseData noHeader = new HttpResponseData("http://site.test/", 200,
                Map.of("content-type", "text/html"), cp1251, Source.NETWORK);
        assertTrue(noHeader.text().contains("Привіт"));

        byte[] utf8 = "<p>Привіт</p>".getBytes(StandardCharsets.UTF_8);
        HttpResponseData withHeader = new HttpResponseData("http://site.test/", 200,
                Map.of("content-type", "text/html; charset=utf-8"), utf8, Source.NETWORK);
        assertTrue(withHeader.text().contains("Привіт"));
    }
}
