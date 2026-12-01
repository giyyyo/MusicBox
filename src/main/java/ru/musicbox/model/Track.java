package ru.musicbox.model;

/**
 * Музыкальная композиция.
 */
public class Track {
    private final String id;
    private final String title;
    private final String artistId;
    private final String artistName;
    private final String albumId;
    private final String albumName;
    private final Long duration;

    public Track(String id, String title, String artistId, String artistName,
                 String albumId, String albumName, Long duration) {
        this.id = id;
        this.title = title;
        this.artistId = artistId;
        this.artistName = artistName;
        this.albumId = albumId;
        this.albumName = albumName;
        this.duration = duration;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getArtistId() { return artistId; }
    public String getArtistName() { return artistName; }
    public String getAlbumId() { return albumId; }
    public String getAlbumName() { return albumName; }
    public Long getDuration() { return duration; }

    public String getFormattedDuration() {
        if (duration == null || duration <= 0) {
            return "неизвестно";
        }
        long totalSeconds = duration / 1000;
        return String.format("%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }
}
