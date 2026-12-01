package ru.musicbox.repository;

import org.springframework.stereotype.Repository;
import ru.musicbox.model.User;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Хранит пользователей в оперативной памяти до перезапуска приложения.
 */
@Repository
public class InMemoryUserRepository implements UserRepository {
    private final Map<Long, User> users = new ConcurrentHashMap<>();

    @Override
    public Optional<User> findById(Long telegramId) {
        return Optional.ofNullable(users.get(telegramId));
    }

    @Override
    public User save(User user) {
        users.put(user.getTelegramId(), user);
        return user;
    }

    @Override
    public boolean existsById(Long telegramId) {
        return users.containsKey(telegramId);
    }
}
