
package ru.musicbox.service;

import org.springframework.stereotype.Service;
import ru.musicbox.model.User;
import ru.musicbox.repository.UserRepository;

import java.util.Set;

/**
 * Создание и получение пользователей бота.
 */
@Service
public class UserService {
    private final UserRepository repository;

    public UserService(UserRepository repository) {
        this.repository = repository;
    }

    public User getOrCreate(Long telegramId, String username) {
        User user = repository.findById(telegramId)
                .orElseGet(() -> repository.save(new User(telegramId, username)));

        if (username != null && !username.equals(user.getUsername())) {
            user.setUsername(username);
        }

        return user;
    }

    // Любимые исполнители

    public boolean addFavoriteArtist(Long telegramId, String artistId) {
        return getOrCreate(telegramId, null).addFavoriteArtist(artistId);
    }

    public boolean removeFavoriteArtist(Long telegramId, String artistId) {
        return getOrCreate(telegramId, null).removeFavoriteArtist(artistId);
    }

    public boolean isFavoriteArtist(Long telegramId, String artistId) {
        return getOrCreate(telegramId, null).hasFavoriteArtist(artistId);
    }

    public Set<String> getFavoriteArtistIds(Long telegramId) {
        return getOrCreate(telegramId, null).getFavoriteArtistIds();
    }

    // Альбомы

    public boolean addAlbum(Long telegramId, String albumId) {
        return getOrCreate(telegramId, null)
                .getCollection().addAlbum(albumId);
    }

    public boolean removeAlbum(Long telegramId, String albumId) {
        return getOrCreate(telegramId, null)
                .getCollection().removeAlbum(albumId);
    }

    public boolean isAlbumSaved(Long telegramId, String albumId) {
        return getOrCreate(telegramId, null)
                .getCollection().containsAlbum(albumId);
    }

    // Песни

    public boolean addTrack(Long telegramId, String trackId) {
        return getOrCreate(telegramId, null)
                .getCollection().addTrack(trackId);
    }

    public boolean removeTrack(Long telegramId, String trackId) {
        return getOrCreate(telegramId, null)
                .getCollection().removeTrack(trackId);
    }

    public boolean isTrackSaved(Long telegramId, String trackId) {
        return getOrCreate(telegramId, null)
                .getCollection().containsTrack(trackId);
    }

    // Получение коллекции

    public Set<String> getAlbumIds(Long telegramId) {
        return getOrCreate(telegramId, null)
                .getCollection().getAlbumIds();
    }

    public Set<String> getTrackIds(Long telegramId) {
        return getOrCreate(telegramId, null)
                .getCollection().getTrackIds();
    }
}
