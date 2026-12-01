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

    public List<Album> parseAlbums(String json) {
        List<Album> albums = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonArray items = root.getAsJsonArray("release-groups");

        for (JsonElement element : items) {
            JsonObject item = element.getAsJsonObject();
            String artistId = null;
            String artistName = null;

            if (item.has("artist-credit") && item.getAsJsonArray("artist-credit").size() > 0) {
                JsonObject credit = item.getAsJsonArray("artist-credit")
                        .get(0).getAsJsonObject();
                if (credit.has("artist")) {
                    artistId = string(credit.getAsJsonObject("artist"), "id");
                    artistName = string(credit.getAsJsonObject("artist"), "name");
                }
            }

            Integer year = null;
            String date = string(item, "first-release-date");
            if (date != null && date.length() >= 4) {
                try { year = Integer.parseInt(date.substring(0, 4)); }
                catch (NumberFormatException ignored) { }
            }

            albums.add(new Album(
                    string(item, "id"), null, string(item, "title"),
                    artistId, artistName, year, new ArrayList<>()
            ));
        }
        return albums;
    }

    public List<Track> parseTracks(String json) {
        List<Track> tracks = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonArray items = root.getAsJsonArray("recordings");

        for (JsonElement element : items) {
            JsonObject item = element.getAsJsonObject();
            String artistId = null;
            String artistName = null;

            if (item.has("artist-credit") && item.getAsJsonArray("artist-credit").size() > 0) {
                JsonObject credit = item.getAsJsonArray("artist-credit")
                        .get(0).getAsJsonObject();
                if (credit.has("artist")) {
                    artistId = string(credit.getAsJsonObject("artist"), "id");
                    artistName = string(credit.getAsJsonObject("artist"), "name");
                }
            }

            Long duration = item.has("length") && !item.get("length").isJsonNull()
                    ? item.get("length").getAsLong() : null;

            tracks.add(new Track(
                    string(item, "id"), string(item, "title"),
                    artistId, artistName, null, null, duration
            ));
        }
        return tracks;
    }

    public Artist parseArtist(String json) {
        JsonObject item = JsonParser.parseString(json).getAsJsonObject();
        return new Artist(
                string(item, "id"), string(item, "name"), string(item, "type"),
                string(item, "country"), nestedString(item, "life-span", "begin"),
                nestedString(item, "life-span", "end"),
                new ArrayList<>(), new ArrayList<>()
        );
    }

    public Album parseAlbum(String json) {
        JsonObject item = JsonParser.parseString(json).getAsJsonObject();
        Integer year = null;
        String date = string(item, "first-release-date");
        if (date != null && date.length() >= 4) {
            try { year = Integer.parseInt(date.substring(0, 4)); }
            catch (NumberFormatException ignored) { }
        }
        return new Album(string(item, "id"), null, string(item, "title"),
                null, null, year, new ArrayList<>());
    }

    public Track parseTrack(String json) {
        JsonObject item = JsonParser.parseString(json).getAsJsonObject();
        Long duration = item.has("length") && !item.get("length").isJsonNull()
                ? item.get("length").getAsLong() : null;
        return new Track(string(item, "id"), string(item, "title"),
                null, null, null, null, duration);
    }

    private String string(JsonObject object, String field) {
        return object.has(field) && !object.get(field).isJsonNull()
                ? object.get(field).getAsString() : null;
    }

    private String nestedString(JsonObject object, String parent, String field) {
        if (!object.has(parent) || object.get(parent).isJsonNull()) return null;
        return string(object.getAsJsonObject(parent), field);
    }
}
