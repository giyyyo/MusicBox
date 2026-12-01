package ru.musicbox.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Музыкальный альбом.
 */
public class Album {
    private final String id;
    private final String releaseId;
    private final String title;
    private final String artistId;
    private final String artistName;
    private final Integer releaseYear;
    private final List<Track> tracks;

    public Album(String id, String releaseId, String title, String artistId,
                 String artistName, Integer releaseYear, List<Track> tracks) {
        this.id = id;
        this.releaseId = releaseId;
        this.title = title;
        this.artistId = artistId;
        this.artistName = artistName;
        this.releaseYear = releaseYear;
        this.tracks = tracks == null ? new ArrayList<>() : new ArrayList<>(tracks);
    }

    public String getId() { return id; }
    public String getReleaseId() { return releaseId; }
    public String getTitle() { return title; }
    public String getArtistId() { return artistId; }
    public String getArtistName() { return artistName; }
    public Integer getReleaseYear() { return releaseYear; }
    public List<Track> getTracks() { return new ArrayList<>(tracks); }
}
