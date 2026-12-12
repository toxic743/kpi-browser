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
import ua.kpi.browser.dom.ElementNode;
import ua.kpi.browser.net.CachingResourceLoaderProxy;
import ua.kpi.browser.net.HttpResourceLoader;
import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.net.ResourceLoader;
import ua.kpi.browser.net.Source;
import ua.kpi.browser.p2p.PeerNode;
import ua.kpi.browser.parser.HtmlParser;
import ua.kpi.browser.resource.Resource;
import ua.kpi.browser.resource.ResourceReference;
import ua.kpi.browser.resource.ResourceType;
import ua.kpi.browser.storage.CacheEntry;
import ua.kpi.browser.storage.InMemoryStorage;
import ua.kpi.browser.storage.PeerAddress;
import ua.kpi.browser.storage.Storage;
import ua.kpi.browser.visitor.ResourceCollectorVisitor;
import ua.kpi.browser.visitor.StatisticsVisitor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BrowserTest {

    // ------------------------------------------------------------ парсер і відвідувачі

    @Test
    public void parserBuildsTreeFromSloppyMarkup() {
        String html = "<!DOCTYPE html><html><body><ul><li>one<li>two</ul>"
                + "<p>first<p>second &amp; &#169;<br><!-- note --></body></html>";
        DocumentNode document = new HtmlParser().parse(html, "http://x/");
        StatisticsVisitor stats = new StatisticsVisitor();
        document.accept(stats);

        assertEquals("doctype html", document.getDoctype().toLowerCase());
        assertEquals(Integer.valueOf(2), stats.getTagCounts().get("li"));
        assertEquals(Integer.valueOf(2), stats.getTagCounts().get("p"));
        assertEquals(1, stats.getComments());
        // незакриті <li> і <p> мають стати сусідами, а не вкластися один в одного
        ElementNode htmlElement = (ElementNode) document.getChildren().get(0);
        ElementNode body = (ElementNode) htmlElement.getChildren().get(0);
        assertEquals(3, body.getChildren().size());
        assertTrue(body.textContent().contains("second & ©"));
    }

    @Test
    public void parserKeepsSpaceBetweenInlineElements() {
        DocumentNode document = new HtmlParser().parse("<p><b>Київ</b> <i>столиця</i></p>\n<p>x</p>", "http://x/");
        ElementNode p = (ElementNode) document.getChildren().get(0);
        assertEquals("Київ столиця", p.textContent());
        assertEquals(2, document.getChildren().size()); // відступ із переносом рядка у дерево не потрапляє
    }

    @Test
    public void parserKeepsScriptBodyAsText() {
        String html = "<script>if (a < b && c > d) { document.write('<p>x</p>'); }</script><p>after</p>";
        DocumentNode document = new HtmlParser().parse(html, "http://x/");
        ElementNode script = (ElementNode) document.getChildren().get(0);
        assertEquals("script", script.getTagName());
        assertTrue(script.textContent().contains("document.write('<p>x</p>')"));
        assertEquals(2, document.getChildren().size());
    }

    @Test
    public void collectorFindsAndResolvesResources() {
        String html = "<head><link rel='stylesheet' href='css/a.css'><style>p{}</style>"
                + "<script src='/js/app.js'></script><script>var x;</script></head>"
                + "<body><img src='pic.png'><img src='pic.png'><img src='data:image/png;base64,AAA'></body>";
        DocumentNode document = new HtmlParser().parse(html, "http://site.test/dir/page.html");
        ResourceCollectorVisitor collector = new ResourceCollectorVisitor("http://site.test/dir/page.html");
        document.accept(collector);
        List<ResourceReference> refs = collector.getReferences();

        assertEquals(5, refs.size()); // повтор pic.png і data:-адресу відкинуто
        assertEquals("http://site.test/dir/css/a.css", refs.get(0).url());
        assertTrue(refs.get(1).isInline());
        assertEquals("http://site.test/js/app.js", refs.get(2).url());
        assertEquals(ResourceType.IMAGE, refs.get(4).type());
        assertEquals("http://site.test/dir/pic.png", refs.get(4).url());
    }

    // ------------------------------------------------------------ ланцюжок обробників

    private static ResponseHandler chain() {
        ResponseHandler first = new SuccessHandler();
        first.linkWith(new RedirectHandler()).linkWith(new NotFoundHandler())
                .linkWith(new GatewayErrorHandler()).linkWith(new FallbackHandler());
        return first;
    }

    private static HttpResponseData response(int status, Map<String, String> headers, String body) {
        return new HttpResponseData("http://site.test/a/b", status, headers,
                body.getBytes(StandardCharsets.UTF_8), Source.NETWORK);
    }

    @Test
    public void chainRoutesEachStatusToItsHandler() {
        NavigationContext ctx = new NavigationContext("http://site.test/a/b");

        HandlingResult ok = chain().handle(response(200, Map.of("content-type", "text/html"), "<p>hi</p>"), ctx);
        assertEquals("SuccessHandler", ok.getHandlerName());
        assertEquals("<p>hi</p>", ok.getHtml());

        HandlingResult moved = chain().handle(response(301, Map.of("location", "../c"), ""), ctx);
        assertTrue(moved.isRedirect());
        assertEquals("http://site.test/c", moved.getRedirectUrl());

        assertTrue(chain().handle(response(404, Map.of(), ""), ctx).getHtml().contains("404"));
        assertTrue(chain().handle(response(502, Map.of(), ""), ctx).getHtml().contains("502"));
        HandlingResult busy = chain().handle(response(503, Map.of("retry-after", "120"), ""), ctx);
        assertEquals("GatewayErrorHandler", busy.getHandlerName());
        assertTrue(busy.getHtml().contains("120"));

        assertEquals("FallbackHandler", chain().handle(response(500, Map.of(), ""), ctx).getHandlerName());
        // 3xx без Location перенаправленням не вважається
        assertEquals("FallbackHandler", chain().handle(response(302, Map.of(), ""), ctx).getHandlerName());
    }

    // ------------------------------------------------------------ замісник

    /** Підставний «сервер»: рахує звернення й за потреби імітує обрив мережі. */
    private static final class CountingLoader implements ResourceLoader {
        final AtomicInteger calls = new AtomicInteger();
        volatile boolean offline;

        @Override
        public HttpResponseData load(String url) throws IOException {
            calls.incrementAndGet();
            if (offline) {
                throw new IOException("offline");
            }
            return new HttpResponseData(url, 200, Map.of("content-type", "text/plain"),
                    "data".getBytes(StandardCharsets.UTF_8), Source.NETWORK);
        }
    }

    @Test
    public void proxyServesRepeatedRequestsFromCache() throws IOException {
        CountingLoader real = new CountingLoader();
        ResourceLoader proxy = new CachingResourceLoaderProxy(real, new InMemoryStorage(), url -> Optional.empty());

        assertEquals(Source.NETWORK, proxy.load("http://site.test/x").source());
        assertEquals(Source.CACHE, proxy.load("http://site.test/x").source());
        assertEquals(Source.CACHE, proxy.load("http://site.test/x#part").source());
        assertEquals(1, real.calls.get());

        proxy.invalidate("http://site.test/x");
        assertEquals(Source.NETWORK, proxy.load("http://site.test/x").source());
        assertEquals(2, real.calls.get());
    }

    @Test
    public void proxyFallsBackToStaleCacheThenToPeers() throws IOException {
        CountingLoader real = new CountingLoader();
        Storage storage = new InMemoryStorage();
        HttpResponseData peerCopy = new HttpResponseData("http://site.test/p", 200,
                Map.of("content-type", "text/html"), new byte[]{1}, Source.PEER);
        ResourceLoader proxy = new CachingResourceLoaderProxy(real, storage,
                url -> url.endsWith("/p") ? Optional.of(peerCopy) : Optional.empty());

        proxy.load("http://site.test/x");
        real.offline = true;
        proxy.invalidate("http://site.test/x");
        assertEquals(Source.CACHE, proxy.load("http://site.test/x").source());   // застаріла копія
        assertEquals(Source.PEER, proxy.load("http://site.test/p").source());    // копія від сусіда
        assertTrue(storage.getCache("http://site.test/p").isPresent());           // і вона вже у власному кеші
        try {
            proxy.load("http://site.test/nowhere");
            throw new AssertionError("очікувалася помилка мережі");
        } catch (IOException expected) {
            assertEquals("offline", expected.getMessage());
        }
    }

    // ------------------------------------------------------------ ядро разом із демо-сервером

    @Test
    public void engineHandlesStatusCodesOfRealServer() throws IOException {
        DemoServer server = new DemoServer();
        server.start(0);
        String base = "http://localhost:" + server.getPort();
        Storage storage = new InMemoryStorage();
        BrowserEngine engine = new BrowserEngine(
                new CachingResourceLoaderProxy(new HttpResourceLoader(), storage, url -> Optional.empty()), storage);
        try {
            PageResult index = engine.navigate(base + "/", false);
            assertEquals(200, index.statusCode());
            assertEquals("Демо-сайт KPI Browser", index.title());
            assertEquals(2, index.resourcesOf(ResourceType.STYLESHEET).size());
            assertEquals(2, index.resourcesOf(ResourceType.SCRIPT).size());
            List<Resource> images = index.resourcesOf(ResourceType.IMAGE);
            assertEquals(3, images.size());
            assertEquals(404, images.get(2).getStatusCode());
            assertTrue(index.resourcesOf(ResourceType.SCRIPT).get(0).getText().contains("function greet"));

            PageResult chained = engine.navigate(base + "/chain", false);
            assertEquals(base + "/about", chained.finalUrl());
            assertEquals(2, chained.redirects().size());
            assertEquals(200, chained.statusCode());

            PageResult loop = engine.navigate(base + "/loop", false);
            assertEquals(NavigationContext.MAX_REDIRECTS, loop.redirects().size());
            assertTrue(loop.html().contains("Забагато перенаправлень"));

            assertEquals(404, engine.navigate(base + "/missing", false).statusCode());
            assertTrue(engine.navigate(base + "/bad-gateway", false).html().contains("502. Помилка шлюзу"));
            PageResult unavailable = engine.navigate(base + "/maintenance", false);
            assertEquals(503, unavailable.statusCode());
            assertTrue(unavailable.html().contains("через 120 с"));

            assertEquals(6, storage.history(100).size());
            assertEquals(7, storage.history(100).get(5).resourceCount());

            server.stop();
            PageResult cached = engine.navigate(base + "/", true);            // сервера немає, але є кеш
            assertEquals(Source.CACHE, cached.source());
            PageResult dead = engine.navigate(base + "/never-visited", false);
            assertEquals(0, dead.statusCode());
            assertTrue(dead.html().contains("Не вдалося відкрити сторінку"));
        } finally {
            server.stop();
            engine.shutdown();
        }
    }

    // ------------------------------------------------------------ P2P

    @Test
    public void peersExchangeNeighboursAndCachedPages() throws IOException {
        Storage storageA = new InMemoryStorage();
        Storage storageB = new InMemoryStorage();
        Storage storageC = new InMemoryStorage();
        storageA.putCache(new CacheEntry("http://site.test/page", "text/html",
                "<p>copy</p>".getBytes(StandardCharsets.UTF_8), 1L));

        try (PeerNode a = new PeerNode(storageA); PeerNode b = new PeerNode(storageB);
             PeerNode c = new PeerNode(storageC)) {
            a.start(0);
            b.start(0);
            c.start(0);

            b.connect("127.0.0.1", a.getPort());
            Optional<HttpResponseData> copy = b.requestFromPeers("http://site.test/page");
            assertTrue(copy.isPresent());
            assertEquals(Source.PEER, copy.get().source());
            assertEquals("<p>copy</p>", copy.get().text());
            assertFalse(b.requestFromPeers("http://site.test/other").isPresent());

            // A запам'ятав B після привітання (обробка на боці A асинхронна — даємо їй час)
            waitUntil(() -> a.getPeers().contains(new PeerAddress("127.0.0.1", b.getPort())));

            // C знає лише B, але через обмін сусідами дізнається про A й дістає сторінку
            c.connect("127.0.0.1", b.getPort());
            assertTrue(c.getPeers().contains(new PeerAddress("127.0.0.1", a.getPort())));
            assertTrue(c.requestFromPeers("http://site.test/page").isPresent());
            assertEquals(2, storageC.peers().size());
        }
    }

    private static void waitUntil(java.util.function.BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + 3000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("умова не виконалася за 3 с");
            }
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
