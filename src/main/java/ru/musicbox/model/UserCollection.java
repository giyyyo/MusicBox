package ru.musicbox.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Коллекция одного пользователя.
 */
public class UserCollection {
    private final Set<String> albumIds = new LinkedHashSet<>();
    private final Set<String> trackIds = new LinkedHashSet<>();

    public boolean addAlbum(String albumId) { return albumIds.add(albumId); }
    public boolean removeAlbum(String albumId) { return albumIds.remove(albumId); }
    public boolean addTrack(String trackId) { return trackIds.add(trackId); }
    public boolean removeTrack(String trackId) { return trackIds.remove(trackId); }
    public boolean containsAlbum(String albumId) { return albumIds.contains(albumId); }
    public boolean containsTrack(String trackId) { return trackIds.contains(trackId); }
    public Set<String> getAlbumIds() { return Collections.unmodifiableSet(albumIds); }
    public Set<String> getTrackIds() { return Collections.unmodifiableSet(trackIds); }
}
