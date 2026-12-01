
package ru.musicbox.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.springframework.stereotype.Component;
import ru.musicbox.model.Album;
import ru.musicbox.model.Artist;
import ru.musicbox.model.Track;

import java.util.ArrayList;
import java.util.List;

/**
 * Преобразует JSON-ответы MusicBrainz в модели приложения.
 */
@Component
public class MusicParser {

    /**
     * Разбирает список исполнителей.
     */
    public List<Artist> parseArtists(String json) {
        List<Artist> artists = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonArray items = root.getAsJsonArray("artists");

        for (JsonElement element : items) {
            JsonObject item = element.getAsJsonObject();

            artists.add(new Artist(
                    string(item, "id"),
                    string(item, "name"),
                    string(item, "type"),
                    string(item, "country"),
                    nestedString(item, "life-span", "begin"),
                    nestedString(item, "life-span", "end"),
                    new ArrayList<>(),
                    new ArrayList<>()
            ));
        }

        return artists;
    }

    /**
     * Разбирает список альбомов исполнителя.
     */
    public List<Album> parseAlbums(String json) {
        List<Album> albums = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();

        if (!root.has("release-groups")) {
            return albums;
        }

        JsonArray items = root.getAsJsonArray("release-groups");

        for (JsonElement element : items) {
            JsonObject item = element.getAsJsonObject();

            String artistId = null;
            String artistName = null;

            if (item.has("artist-credit")
                    && item.getAsJsonArray("artist-credit").size() > 0) {

                JsonObject credit = item.getAsJsonArray("artist-credit")
                        .get(0).getAsJsonObject();

                if (credit.has("artist")) {
                    artistId = string(credit.getAsJsonObject("artist"), "id");
                    artistName = string(credit.getAsJsonObject("artist"), "name");
                }
            }

            Integer year = parseYear(string(item, "first-release-date"));

            albums.add(new Album(
                    string(item, "id"),
                    null,
                    string(item, "title"),
                    artistId,
                    artistName,
                    year,
                    new ArrayList<>()
            ));
        }

        return albums;
    }

    /**
     * Разбирает список песен из поисковой выдачи.
     */
    public List<Track> parseTracks(String json) {
        List<Track> tracks = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonArray items = root.getAsJsonArray("recordings");

        for (JsonElement element : items) {
            JsonObject item = element.getAsJsonObject();

            String artistId = null;
            String artistName = null;

            if (item.has("artist-credit")
                    && item.getAsJsonArray("artist-credit").size() > 0) {

                JsonObject credit = item.getAsJsonArray("artist-credit")
                        .get(0).getAsJsonObject();

                if (credit.has("artist")) {
                    artistId = string(credit.getAsJsonObject("artist"), "id");
                    artistName = string(credit.getAsJsonObject("artist"), "name");
                }
            }

            tracks.add(new Track(
                    string(item, "id"),
                    string(item, "title"),
                    artistId,
                    artistName,
                    null,
                    null,
                    longValue(item, "length")
            ));
        }

        return tracks;
    }

    /**
     * Разбирает подробную информацию об исполнителе.
     */
    public Artist parseArtist(String json) {
        JsonObject item = JsonParser.parseString(json).getAsJsonObject();

        return new Artist(
                string(item, "id"),
                string(item, "name"),
                string(item, "type"),
                string(item, "country"),
                nestedString(item, "life-span", "begin"),
                nestedString(item, "life-span", "end"),
                parseGenres(item),
                new ArrayList<>()
        );
    }

    /**
     * Разбирает карточку альбома и получает ID первого доступного издания.
     */
    public Album parseAlbum(String json) {
        JsonObject item = JsonParser.parseString(json).getAsJsonObject();

        String releaseId = null;

        if (item.has("releases")
                && item.getAsJsonArray("releases").size() > 0) {

            JsonObject release = item.getAsJsonArray("releases")
                    .get(0).getAsJsonObject();

            releaseId = string(release, "id");
        }

        String artistId = null;
        String artistName = null;

        if (item.has("artist-credit")
                && item.getAsJsonArray("artist-credit").size() > 0) {

            JsonObject credit = item.getAsJsonArray("artist-credit")
                    .get(0).getAsJsonObject();

            if (credit.has("artist")) {
                artistId = string(credit.getAsJsonObject("artist"), "id");
                artistName = string(credit.getAsJsonObject("artist"), "name");
            }
        }

        return new Album(
                string(item, "id"),
                releaseId,
                string(item, "title"),
                artistId,
                artistName,
                parseYear(string(item, "first-release-date")),
                new ArrayList<>()
        );
    }

    /**
     * Разбирает композиции конкретного издания альбома.
     */
    public List<Track> parseReleaseTracks(String json) {
        List<Track> tracks = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();

        if (!root.has("media")) {
            return tracks;
        }

        JsonArray media = root.getAsJsonArray("media");

        for (JsonElement mediumElement : media) {
            JsonObject medium = mediumElement.getAsJsonObject();

            if (!medium.has("tracks")) {
                continue;
            }

            JsonArray items = medium.getAsJsonArray("tracks");

            for (JsonElement element : items) {
                JsonObject item = element.getAsJsonObject();

                if (!item.has("recording")) {
                    continue;
                }

                JsonObject recording = item.getAsJsonObject("recording");

                tracks.add(new Track(
                        string(recording, "id"),
                        string(item, "title"),
                        null,
                        null,
                        string(root, "id"),
                        string(root, "title"),
                        longValue(item, "length")
                ));
            }
        }

        return tracks;
    }

    /**
     * Разбирает подробную информацию о песне.
     */
    public Track parseTrack(String json) {
        JsonObject item = JsonParser.parseString(json).getAsJsonObject();

        String artistId = null;
        String artistName = null;

        if (item.has("artist-credit")
                && item.getAsJsonArray("artist-credit").size() > 0) {

            JsonObject credit = item.getAsJsonArray("artist-credit")
                    .get(0).getAsJsonObject();

            if (credit.has("artist")) {
                artistId = string(credit.getAsJsonObject("artist"), "id");
                artistName = string(credit.getAsJsonObject("artist"), "name");
            }
        }

        String albumId = null;
        String albumName = null;

        if (item.has("releases")
                && item.getAsJsonArray("releases").size() > 0) {

            JsonObject release = item.getAsJsonArray("releases")
                    .get(0).getAsJsonObject();

            albumId = string(release, "id");
            albumName = string(release, "title");
        }

        return new Track(
                string(item, "id"),
                string(item, "title"),
                artistId,
                artistName,
                albumId,
                albumName,
                longValue(item, "length")
        );
    }

    /**
     * Извлекает жанры исполнителя.
     */
    private List<String> parseGenres(JsonObject item) {
        List<String> genres = new ArrayList<>();

        if (!item.has("genres")) {
            return genres;
        }

        JsonArray items = item.getAsJsonArray("genres");

        for (JsonElement element : items) {
            JsonObject genre = element.getAsJsonObject();
            String name = string(genre, "name");

            if (name != null) {
                genres.add(name);
            }
        }

        return genres;
    }

    private Integer parseYear(String date) {
        if (date == null || date.length() < 4) {
            return null;
        }

        try {
            return Integer.parseInt(date.substring(0, 4));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private Long longValue(JsonObject object, String field) {
        if (!object.has(field) || object.get(field).isJsonNull()) {
            return null;
        }

        try {
            return object.get(field).getAsLong();
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String string(JsonObject object, String field) {
        return object.has(field) && !object.get(field).isJsonNull()
                ? object.get(field).getAsString()
                : null;
    }

    private String nestedString(JsonObject object, String parent, String field) {
        if (!object.has(parent) || object.get(parent).isJsonNull()) {
            return null;
        }

        return string(object.getAsJsonObject(parent), field);
    }
}
