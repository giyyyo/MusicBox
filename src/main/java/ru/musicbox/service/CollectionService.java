package ru.musicbox.service;

import org.springframework.stereotype.Service;
import ru.musicbox.model.User;

import java.util.Set;

/**
 * Управление коллекцией пользователя.
 */
@Service
public class CollectionService {
    public boolean addAlbum(User user, String albumId) {
        return user.getCollection().addAlbum(albumId);
    }

    public boolean removeAlbum(User user, String albumId) {
        return user.getCollection().removeAlbum(albumId);
    }

    public boolean addTrack(User user, String trackId) {
        return user.getCollection().addTrack(trackId);
    }

    public boolean removeTrack(User user, String trackId) {
        return user.getCollection().removeTrack(trackId);
    }

    public Set<String> getAlbumIds(User user) {
        return user.getCollection().getAlbumIds();
    }

    public Set<String> getTrackIds(User user) {
        return user.getCollection().getTrackIds();
    }
}
