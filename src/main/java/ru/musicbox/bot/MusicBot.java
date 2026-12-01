package ru.musicbox.bot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import ru.musicbox.keyboard.KeyboardFactory;
import ru.musicbox.model.User;
import ru.musicbox.service.UserService;

/**
 * Получает обновления Telegram и отвечает пользователям.
 */
@Service
public class MusicBot extends TelegramLongPollingBot {
    private final String botName;
    private final String token;
    private final KeyboardFactory keyboardFactory;
    private final UserService userService;

    public MusicBot(@Value("${telegram.botName}") String botName,
                    @Value("${telegram.token}") String token,
                    KeyboardFactory keyboardFactory,
                    UserService userService) {
        this.botName = botName;
        this.token = token;
        this.keyboardFactory = keyboardFactory;
        this.userService = userService;
    }

    @Override
    public String getBotUsername() {
        return botName;
    }

    @Override
    public String getBotToken() {
        return token;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update == null || !update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        Long chatId = update.getMessage().getChatId();
        Long telegramId = update.getMessage().getFrom().getId();
        String username = update.getMessage().getFrom().getUserName();
        String text = update.getMessage().getText().trim();

        User user = userService.getOrCreate(telegramId, username);

        if (text.equals("/start")) {
            send(chatId, "Привет! Я MusicBox 🎧\nЗдесь можно искать исполнителей, альбомы и песни, а также собирать свою музыкальную коллекцию.", true);
        } else if (text.equals("/help") || text.equals("ℹ️ Помощь")) {
            send(chatId, "Выбери действие в меню:\n🔎 Поиск музыки — поиск исполнителей, альбомов и песен.\n📚 Моя коллекция — сохранённая музыка.\n❤️ Любимые исполнители — твой список артистов.", true);
        } else if (text.equals("🔎 Поиск музыки")) {
            send(chatId, "Что будем искать?", false, true);
        } else if (text.equals("📚 Моя коллекция")) {
            send(chatId, "В коллекции пока " + user.getCollection().getAlbumIds().size()
                    + " альбомов и " + user.getCollection().getTrackIds().size() + " песен.", true);
        } else if (text.equals("❤️ Любимые исполнители")) {
            send(chatId, "В избранном исполнителей: "
                    + user.getFavoriteArtistIds().size(), true);
        } else if (text.equals("⬅️ Главное меню")) {
            send(chatId, "Главное меню MusicBox 🎧", true);
        } else if (text.equals("🎤 Исполнители") || text.equals("💿 Альбомы")
                || text.equals("🎵 Песни")) {
            send(chatId, "Отправь название для поиска: " + text, true);
        } else {
            send(chatId, "Я пока не распознал команду. Используй кнопки меню или /help.", true);
        }
    }

    private void send(Long chatId, String text, boolean mainMenu) {
        send(chatId, text, mainMenu, false);
    }

    private void send(Long chatId, String text, boolean mainMenu, boolean searchMenu) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);
        if (mainMenu) {
            message.setReplyMarkup(keyboardFactory.mainMenu());
        } else if (searchMenu) {
            message.setReplyMarkup(keyboardFactory.searchMenu());
        }
        try {
            execute(message);
        } catch (TelegramApiException exception) {
            throw new IllegalStateException("Не удалось отправить сообщение в Telegram", exception);
        }
    }
}
