package ua.kpi.browser.demo;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Невеликий локальний веб-сервер для демонстрації та тестів.
 * Віддає сторінки з CSS, JavaScript і зображеннями, а також усі коди відповідей,
 * які браузер має обробляти: 301, 302, 404, 502, 503.
 */
public class DemoServer {

    private HttpServer server;

    public synchronized void start(int port) throws IOException {
        if (server != null) {
            return;
        }
        HttpServer http = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        http.createContext("/", this::route);
        http.start();
        server = http;
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    public synchronized boolean isRunning() {
        return server != null;
    }

    public synchronized int getPort() {
        return server == null ? -1 : server.getAddress().getPort();
    }

    private void route(HttpExchange exchange) throws IOException {
        try {
            switch (exchange.getRequestURI().getPath()) {
                case "/", "/index.html" -> send(exchange, 200, "text/html; charset=utf-8", bytes(INDEX));
                case "/about" -> send(exchange, 200, "text/html; charset=utf-8", bytes(ABOUT));
                case "/style.css" -> send(exchange, 200, "text/css; charset=utf-8", bytes(STYLE));
                case "/app.js" -> send(exchange, 200, "application/javascript; charset=utf-8", bytes(SCRIPT));
                case "/logo.png" -> send(exchange, 200, "image/png", picture("KPI", new Color(0x1F4E79), 240, 90));
                case "/photo.png" -> send(exchange, 200, "image/png", picture("demo", new Color(0x2E7D32), 320, 160));
                case "/old-page" -> redirect(exchange, 301, "/about");
                case "/temp" -> redirect(exchange, 302, "/");
                case "/chain" -> redirect(exchange, 302, "/old-page");
                case "/loop" -> redirect(exchange, 302, "/loop");
                case "/bad-gateway" -> send(exchange, 502, "text/html; charset=utf-8", bytes("<h1>502 Bad Gateway</h1>"));
                case "/maintenance" -> {
                    exchange.getResponseHeaders().set("Retry-After", "120");
                    send(exchange, 503, "text/html; charset=utf-8", bytes("<h1>503 Service Unavailable</h1>"));
                }
                case "/forbidden" -> send(exchange, 403, "text/html; charset=utf-8", bytes("<h1>403 Forbidden</h1>"));
                default -> send(exchange, 404, "text/html; charset=utf-8", bytes("<h1>404 Not Found</h1>"));
            }
        } finally {
            exchange.close();
        }
    }

    private static void redirect(HttpExchange exchange, int status, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(status, -1);
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /** Малює PNG-зображення з написом: демо-серверу не потрібні файли на диску. */
    private static byte[] picture(String caption, Color color, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, color, width, height, color.brighter().brighter()));
        g.fillRect(0, 0, width, height);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, height / 2));
        int textWidth = g.getFontMetrics().stringWidth(caption);
        g.drawString(caption, (width - textWidth) / 2, height * 2 / 3);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static final String INDEX = """
            <!DOCTYPE html>
            <html lang="uk">
            <head>
              <meta charset="utf-8">
              <title>Демо-сайт KPI Browser</title>
              <link rel="stylesheet" href="/style.css">
              <style>
                .note { color: #555; font-style: italic; }
              </style>
              <script src="/app.js"></script>
            </head>
            <body>
              <!-- Головна сторінка демонстраційного сайту -->
              <header>
                <img src="/logo.png" alt="Логотип">
                <h1>Демонстраційний сайт</h1>
              </header>
              <p>Ця сторінка підключає <b>зовнішню таблицю стилів</b>, вбудований стиль,
                 <i>зовнішній і вбудований сценарії</i> та три зображення, одного з яких не існує.</p>
              <h2>Перевірка кодів відповіді</h2>
              <ul>
                <li><a href="/about">Звичайна сторінка (200)</a>
                <li><a href="/old-page">Постійне перенаправлення (301 → /about)</a>
                <li><a href="/temp">Тимчасове перенаправлення (302 → /)</a>
                <li><a href="/chain">Ланцюжок перенаправлень (302 → 301 → /about)</a>
                <li><a href="/loop">Зациклене перенаправлення</a>
                <li><a href="/missing">Неіснуюча сторінка (404)</a>
                <li><a href="/bad-gateway">Помилка шлюзу (502)</a>
                <li><a href="/maintenance">Сервіс недоступний (503)</a>
                <li><a href="/forbidden">Доступ заборонено (403)</a>
              </ul>
              <h2>Зображення</h2>
              <p><img src="/photo.png" alt="Тестове зображення"></p>
              <p><img src="/no-such-image.png" alt="Зображення, якого немає"></p>
              <table>
                <tr><th>Ресурс</th><th>Тип</th></tr>
                <tr><td>/style.css</td><td>CSS</td></tr>
                <tr><td>/app.js</td><td>JavaScript</td></tr>
              </table>
              <p class="note">Сторінку згенеровано вбудованим демо-сервером.</p>
              <script>
                console.log("Вбудований сценарій виконано б у повноцінному браузері");
              </script>
            </body>
            </html>
            """;

    private static final String ABOUT = """
            <!DOCTYPE html>
            <html lang="uk">
            <head>
              <meta charset="utf-8">
              <title>Про демо-сайт</title>
              <link rel="stylesheet" href="/style.css">
            </head>
            <body>
              <h1>Про демо-сайт</h1>
              <p>Сюди ведуть перенаправлення з адрес <code>/old-page</code> і <code>/chain</code>.</p>
              <p><a href="/">На головну</a></p>
            </body>
            </html>
            """;

    private static final String STYLE = """
            /* Таблиця стилів демо-сайту */
            body { font-family: sans-serif; margin: 2em; color: #222; }
            h1 { color: #1f4e79; }
            a { color: #0b5cad; }
            table { border-collapse: collapse; }
            td, th { border: 1px solid #999; padding: 4px 8px; }
            """;

    private static final String SCRIPT = """
            // Зовнішній сценарій демо-сайту
            function greet(name) {
                return "Привіт, " + name + "!";
            }
            document.addEventListener("DOMContentLoaded", function () {
                console.log(greet("KPI Browser"));
            });
            """;

    /** Самостійний запуск: java -cp ... ua.kpi.browser.demo.DemoServer [порт] */
    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        new DemoServer().start(port);
        System.out.println("Демо-сервер працює: http://localhost:" + port + "/  (Ctrl+C — зупинити)");
    }
}
