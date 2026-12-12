package ua.kpi.browser;

import ua.kpi.browser.core.BrowserEngine;
import ua.kpi.browser.demo.DemoServer;
import ua.kpi.browser.net.CachingResourceLoaderProxy;
import ua.kpi.browser.net.HttpResourceLoader;
import ua.kpi.browser.net.ResourceLoader;
import ua.kpi.browser.p2p.PeerNode;
import ua.kpi.browser.storage.Storage;
import ua.kpi.browser.storage.StorageFactory;
import ua.kpi.browser.ui.BrowserFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Точка входу. Параметри командного рядка:
 * <pre>
 *   --profile=ІМ'Я    окремий файл бази даних ~/.kpi-browser/browser-ІМ'Я.db (для кількох екземплярів)
 *   --p2p-port=ПОРТ   одразу запустити P2P-вузол на цьому порту
 *   --demo[=ПОРТ]     одразу запустити демо-сервер (типово порт 8080)
 *   АДРЕСА            сторінка, яку відкрити після запуску
 * </pre>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        String profile = "default";
        int p2pPort = -1;
        int demoPort = -1;
        String startUrl = BrowserEngine.HOME_URL;

        for (String arg : args) {
            if (arg.startsWith("--profile=")) {
                profile = arg.substring("--profile=".length()).replaceAll("[^\\w-]", "_");
            } else if (arg.startsWith("--p2p-port=")) {
                p2pPort = Integer.parseInt(arg.substring("--p2p-port=".length()));
            } else if (arg.equals("--demo")) {
                demoPort = 8080;
            } else if (arg.startsWith("--demo=")) {
                demoPort = Integer.parseInt(arg.substring("--demo=".length()));
            } else if (!arg.startsWith("--")) {
                startUrl = arg;
            }
        }

        // Складання системи: реальний завантажувач загортається в кешувальний замісник.
        Storage storage = StorageFactory.open(databasePath(profile));
        PeerNode peerNode = new PeerNode(storage);
        ResourceLoader loader = new CachingResourceLoaderProxy(new HttpResourceLoader(), storage, peerNode);
        BrowserEngine engine = new BrowserEngine(loader, storage);
        DemoServer demoServer = new DemoServer();
        engine.setDemoStatus(demoServer::isRunning);

        try {
            if (demoPort > 0) {
                demoServer.start(demoPort);
                engine.setDemoPort(demoPort);
            }
            if (p2pPort > 0) {
                peerNode.start(p2pPort);
            }
        } catch (Exception e) {
            System.err.println("Не вдалося запустити службу: " + e.getMessage());
        }

        String title = "KPI Browser — профіль «" + profile + "»";
        String url = startUrl;
        SwingUtilities.invokeLater(() -> {
            try {
                for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                    if ("Nimbus".equals(info.getName())) {
                        UIManager.setLookAndFeel(info.getClassName());
                    }
                }
            } catch (Exception ignored) {
                // лишається стандартне оформлення
            }
            BrowserFrame frame = new BrowserFrame(title, engine, storage, peerNode, demoServer);
            frame.setVisible(true);
            frame.navigate(url, true, false);
        });
    }

    /**
     * База даних лежить у домашньому каталозі користувача (~/.kpi-browser),
     * а не поруч із програмою: каталог програми може бути недоступний для запису.
     */
    private static String databasePath(String profile) {
        Path dir = Path.of(System.getProperty("user.home"), ".kpi-browser");
        try {
            Files.createDirectories(dir);
            return dir.resolve("browser-" + profile + ".db").toString();
        } catch (IOException e) {
            return "browser-" + profile + ".db"; // запасний варіант — поточний каталог
        }
    }
}
