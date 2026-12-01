package ru.musicbox.repository;

import ru.musicbox.model.User;

import java.util.Optional;

/**
 * Контракт хранилища пользователей.
 */
public interface UserRepository {
    Optional<User> findById(Long telegramId);
    User save(User user);
    boolean existsById(Long telegramId);
}
