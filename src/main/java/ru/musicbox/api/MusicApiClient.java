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

    private String get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .header("User-Agent", "MusicBox/1.0 (educational project)")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 503) {
            throw new IOException("MusicBrainz временно ограничил запросы. Попробуйте позже.");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("MusicBrainz вернул HTTP " + response.statusCode());
        }
        return response.body();
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
