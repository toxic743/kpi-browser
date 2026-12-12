package ua.kpi.browser.net;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Реальний суб'єкт патерну Proxy: звертається до сервера по HTTP/HTTPS.
 * Перенаправлення навмисно вимкнені — їх обробляє ланцюжок обробників відповіді.
 */
public class HttpResourceLoader implements ResourceLoader {

    private static final String USER_AGENT = "KpiBrowser/1.0 (coursework; Java HttpClient)";

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public HttpResponseData load(String url) throws IOException {
        try {
            HttpRequest request = HttpRequest.newBuilder(new URI(url))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "*/*")
                    .GET()
                    .build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());

            Map<String, String> headers = new HashMap<>();
            response.headers().map().forEach((name, values) ->
                    headers.put(name.toLowerCase(Locale.ROOT), String.join(", ", values)));
            return new HttpResponseData(url, response.statusCode(), headers, response.body(), Source.NETWORK);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Запит перервано", e);
        } catch (IOException e) {
            throw new IOException(describe(e), e);
        } catch (Exception e) {
            // URISyntaxException, IllegalArgumentException: адреса не є коректною http(s)-адресою
            throw new IOException("Некоректна адреса: " + url, e);
        }
    }

    private static String describe(IOException e) {
        String name = e.getClass().getSimpleName();
        if (name.contains("ConnectException")) {
            return "Не вдалося встановити з'єднання із сервером";
        }
        if (name.contains("Timeout")) {
            return "Сервер не відповів за відведений час";
        }
        if (name.contains("UnresolvedAddress") || name.contains("UnknownHost")) {
            return "Не вдалося знайти сервер за цим іменем";
        }
        if (name.contains("SSL")) {
            return "Помилка захищеного з'єднання (TLS)";
        }
        String message = e.getMessage();
        return message == null || message.isBlank() ? "Помилка мережі (" + name + ")" : message;
    }
}
