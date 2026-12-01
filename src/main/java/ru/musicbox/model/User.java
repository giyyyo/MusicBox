package ru.musicbox.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Пользователь Telegram.
 */
public class User {
    private final Long telegramId;
    private String username;
    private final UserCollection collection = new UserCollection();
    private final Set<String> favoriteArtistIds = new LinkedHashSet<>();

    public User(Long telegramId, String username) {
        this.telegramId = telegramId;
        this.username = username;
    }

    public Long getTelegramId() { return telegramId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public UserCollection getCollection() { return collection; }

    public boolean addFavoriteArtist(String artistId) {
        return favoriteArtistIds.add(artistId);
    }

    public boolean removeFavoriteArtist(String artistId) {
        return favoriteArtistIds.remove(artistId);
    }

    public boolean hasFavoriteArtist(String artistId) {
        return favoriteArtistIds.contains(artistId);
    }

    public Set<String> getFavoriteArtistIds() {
        return Collections.unmodifiableSet(favoriteArtistIds);
    }
}
