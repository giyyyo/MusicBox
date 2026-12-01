package ru.musicbox.service;

import org.springframework.stereotype.Service;
import ru.musicbox.model.User;

import java.util.Set;

/**
 * Управление любимыми исполнителями пользователя.
 */
@Service
public class FavoriteService {
    public boolean add(User user, String artistId) {
        return user.addFavoriteArtist(artistId);
    }

    public boolean remove(User user, String artistId) {
        return user.removeFavoriteArtist(artistId);
    }

    public Set<String> getFavorites(User user) {
        return user.getFavoriteArtistIds();
    }
}
