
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

    public String searchArtists(String query) throws IOException, InterruptedException {
        return get("/artist/?query=" + encode("artist:" + query) + "&fmt=json&limit=10");
    }

    public String searchAlbums(String query) throws IOException, InterruptedException {
        return get("/release-group/?query=" + encode("releasegroup:" + query)
                + "&fmt=json&limit=10");
    }

    public String searchTracks(String query) throws IOException, InterruptedException {
        return get("/recording/?query=" + encode("recording:" + query)
                + "&fmt=json&limit=10");
    }

    public String getArtist(String id) throws IOException, InterruptedException {
        return get("/artist/" + encode(id) + "?fmt=json&inc=genres+artist-rels");
    }

    public String getReleaseGroup(String id) throws IOException, InterruptedException {
        return get("/release-group/" + encode(id) + "?fmt=json");
    }

    public String getRecording(String id) throws IOException, InterruptedException {
        return get("/recording/" + encode(id) + "?fmt=json&inc=artists+releases");
    }

    /**
     * Выполняет GET-запрос с ограничением частоты обращений.
     */
    private synchronized String get(String path)
            throws IOException, InterruptedException {

        long currentTime = System.currentTimeMillis();
        long elapsedTime = currentTime - lastRequestTime;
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

        if (statusCode == 429) {
            throw new IOException(
                    "MusicBrainz ограничил частоту запросов (HTTP 429). Попробуйте позже."
            );
        }

        if (statusCode == 503) {
            throw new IOException(
                    "MusicBrainz временно недоступен или ограничил запросы (HTTP 503)."
            );
        }

        if (statusCode < 200 || statusCode >= 300) {
            throw new IOException(
                    "MusicBrainz вернул HTTP " + statusCode
                            + ". Ответ сервера: "
                            + response.body().substring(
                            0, Math.min(response.body().length(), 300))
            );
        }

        return response.body();
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
