
package ru.musicbox.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Выполняет HTTP-запросы к MusicBrainz.
 */
@Component
public class MusicApiClient {

    private final HttpClient httpClient;
    private final String baseUrl;

    // Время последнего запроса.
    private long lastRequestTime = 0;

    // Минимальный интервал между запросами — 1,1 секунды.
    private static final long REQUEST_INTERVAL = 1100;

    public MusicApiClient(@Value("${musicbrainz.baseUrl}") String baseUrl) {
        this.baseUrl = baseUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public String searchArtists(String query, int offset)
            throws IOException, InterruptedException {
        return get("/artist/?query=" + encode("artist:" + query)
                + "&fmt=json&limit=10&offset=" + offset);
    }

    public String searchAlbums(String query) throws IOException, InterruptedException {
        return get("/release-group/?query=" + encode("releasegroup:" + query)
                + "&fmt=json&limit=10");
    }
    /**
     * Получает альбомы конкретного исполнителя.
     */
    public String getArtistAlbums(String artistId)
            throws IOException, InterruptedException {
        return get("/release-group/?artist=" + encode(artistId)
                + "&fmt=json&limit=100");
    }


    public String searchTracks(String query) throws IOException, InterruptedException {
        return get("/recording/?query=" + encode("recording:" + query)
                + "&fmt=json&limit=10");
    }

    public String getArtist(String id) throws IOException, InterruptedException {
        return get("/artist/" + encode(id) + "?fmt=json&inc=genres+artist-rels");
    }

    public String getReleaseGroup(String id) throws IOException, InterruptedException {
        return get("/release-group/" + encode(id) + "?fmt=json&inc=releases");
    }

    /**
     * Получает конкретный релиз альбома вместе с его композициями.
     */
    public String getRelease(String id) throws IOException, InterruptedException {
        return get("/release/" + encode(id) + "?fmt=json&inc=recordings");
    }


    public String getRecording(String id) throws IOException, InterruptedException {
        return get("/recording/" + encode(id) + "?fmt=json&inc=artists+releases");
    }
    /**
     * Выполняет GET-запрос с ограничением частоты обращений
     * и повторными попытками при временных ошибках сервера.
     */
    private synchronized String get(String path)
            throws IOException, InterruptedException {

        int maxRetries = 3;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {

            // Соблюдаем интервал между запросами.
            long elapsedTime = System.currentTimeMillis() - lastRequestTime;
            long waitTime = REQUEST_INTERVAL - elapsedTime;

            if (waitTime > 0) {
                Thread.sleep(waitTime);
            }

            lastRequestTime = System.currentTimeMillis();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json")
                    .header("User-Agent", "MusicBox/1.0 (educational project)")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString());

            int statusCode = response.statusCode();

            // Успешный запрос.
            if (statusCode >= 200 && statusCode < 300) {
                return response.body();
            }

            // Временная недоступность сервера.
            if (statusCode == 503) {

                if (attempt < maxRetries) {
                    long delay = 2000L * (1L << attempt);

                    System.out.println(
                            "MusicBrainz вернул 503. Повторная попытка через "
                                    + delay / 1000 + " сек."
                    );

                    Thread.sleep(delay);
                    continue;
                }

                throw new IOException(
                        "MusicBrainz временно недоступен (HTTP 503). "
                                + "Количество попыток исчерпано."
                );
            }

            // Ограничение частоты запросов.
            if (statusCode == 429) {

                if (attempt < maxRetries) {
                    long delay = getRetryDelay(response);

                    System.out.println(
                            "MusicBrainz ограничил запросы (HTTP 429). "
                                    + "Повторная попытка через "
                                    + delay / 1000 + " сек."
                    );

                    Thread.sleep(delay);
                    continue;
                }

                throw new IOException(
                        "MusicBrainz ограничил частоту запросов (HTTP 429). "
                                + "Количество попыток исчерпано."
                );
            }

            // Остальные ошибки.
            throw new IOException(
                    "MusicBrainz вернул HTTP " + statusCode
                            + ". Ответ сервера: "
                            + response.body().substring(
                            0, Math.min(response.body().length(), 300))
            );
        }

        throw new IOException("Не удалось выполнить запрос к MusicBrainz.");
    }

    /**
     * Определяет время ожидания после HTTP 429.
     */
    private long getRetryDelay(HttpResponse<String> response) {

        String retryAfter = response.headers()
                .firstValue("Retry-After")
                .orElse(null);

        if (retryAfter != null) {
            try {
                return Math.max(1000L, Long.parseLong(retryAfter) * 1000L);
            } catch (NumberFormatException ignored) {
                // Если заголовок имеет другой формат,
                // используем стандартное время ожидания.
            }
        }

        return 5000L;
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
