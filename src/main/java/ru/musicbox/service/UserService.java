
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

    public boolean addFavoriteArtist(Long telegramId, String artistId) {
        User user = getOrCreate(telegramId, null);
        return user.addFavoriteArtist(artistId);
    }

    public boolean removeFavoriteArtist(Long telegramId, String artistId) {
        User user = getOrCreate(telegramId, null);
        return user.removeFavoriteArtist(artistId);
    }

    public boolean isFavoriteArtist(Long telegramId, String artistId) {
        User user = getOrCreate(telegramId, null);
        return user.hasFavoriteArtist(artistId);
    }

    public Set<String> getFavoriteArtistIds(Long telegramId) {
        User user = getOrCreate(telegramId, null);
        return user.getFavoriteArtistIds();
    }
}
