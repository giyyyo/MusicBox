
package ru.musicbox.bot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import ru.musicbox.keyboard.KeyboardFactory;
import ru.musicbox.model.Artist;
import ru.musicbox.model.User;
import ru.musicbox.service.MusicService;
import ru.musicbox.service.UserService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Получает обновления Telegram и отвечает пользователям.
 */
@Service
public class MusicBot extends TelegramLongPollingBot {

    private final String botName;
    private final String token;
    private final KeyboardFactory keyboardFactory;
    private final UserService userService;
    private final MusicService musicService;

    // Пользователи, которые сейчас вводят поисковый запрос.
    private final Set<Long> waitingForArtistQuery = ConcurrentHashMap.newKeySet();

    // Результаты поиска отдельно для каждого пользователя.
    private final Map<Long, List<Artist>> artistSearchResults = new ConcurrentHashMap<>();

    public MusicBot(@Value("${telegram.botName}") String botName,
                    @Value("${telegram.token}") String token,
                    KeyboardFactory keyboardFactory,
                    UserService userService,
                    MusicService musicService) {
        this.botName = botName;
        this.token = token;
        this.keyboardFactory = keyboardFactory;
        this.userService = userService;
        this.musicService = musicService;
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
        if (update == null) {
            return;
        }

        if (update.hasCallbackQuery()) {
            handleCallback(update.getCallbackQuery());
            return;
        }

        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        Long chatId = update.getMessage().getChatId();
        Long telegramId = update.getMessage().getFrom().getId();
        String username = update.getMessage().getFrom().getUserName();
        String text = update.getMessage().getText().trim();

        User user = userService.getOrCreate(telegramId, username);

        if (text.equals("/start")) {
            waitingForArtistQuery.remove(telegramId);
            send(chatId, "Привет! Я MusicBox 🎧\n"
                    + "Здесь можно искать исполнителей, альбомы и песни, "
                    + "а также собирать свою музыкальную коллекцию.", true);

        } else if (text.equals("/help") || text.equals("ℹ️ Помощь")) {
            send(chatId, "Выбери действие в меню:\n"
                    + "🔎 Поиск музыки — поиск исполнителей, альбомов и песен.\n"
                    + "📚 Моя коллекция — сохранённая музыка.\n"
                    + "❤️ Любимые исполнители — твой список артистов.", true);

        } else if (text.equals("🔎 Поиск музыки")) {
            waitingForArtistQuery.remove(telegramId);
            send(chatId, "Что будем искать?", false, true);

        } else if (text.equals("📚 Моя коллекция")) {
            send(chatId, "В коллекции пока "
                    + user.getCollection().getAlbumIds().size()
                    + " альбомов и "
                    + user.getCollection().getTrackIds().size()
                    + " песен.", true);

        } else if (text.equals("❤️ Любимые исполнители")) {
            send(chatId, "В избранном исполнителей: "
                    + user.getFavoriteArtistIds().size(), true);

        } else if (text.equals("⬅️ Главное меню")) {
            waitingForArtistQuery.remove(telegramId);
            send(chatId, "Главное меню MusicBox 🎧", true);

        } else if (text.equals("🎤 Исполнители")) {
            waitingForArtistQuery.add(telegramId);
            send(chatId, "Введи название исполнителя или группы 🎤", false);

        } else if (text.equals("💿 Альбомы") || text.equals("🎵 Песни")) {
            send(chatId, "Этот раздел пока в разработке. Скоро добавим его!", false);

        } else if (waitingForArtistQuery.contains(telegramId)) {
            searchArtists(chatId, telegramId, text);

        } else {
            send(chatId, "Я пока не распознал команду. Используй кнопки меню или /help.", true);
        }
    }

    /**
     * Ищет исполнителей в MusicBrainz.
     */
    private void searchArtists(Long chatId, Long telegramId, String query) {
        if (query.isBlank()) {
            send(chatId, "Название не должно быть пустым. Попробуй ещё раз.", false);
            return;
        }

        waitingForArtistQuery.remove(telegramId);
        send(chatId, "Ищу исполнителей... 🔎", false);

        try {
            List<Artist> artists = musicService.searchArtists(query);

            if (artists.isEmpty()) {
                send(chatId, "По запросу «" + query + "» ничего не найдено. "
                        + "Попробуй другое название.", true);
                return;
            }

            artistSearchResults.put(telegramId, artists);

            sendArtistResults(chatId, artists);

        } catch (IOException | InterruptedException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            send(chatId, "Не удалось выполнить поиск. "
                    + "Возможно, MusicBrainz временно недоступен. Попробуй позже.", true);
            exception.printStackTrace();
        }
    }

    /**
     * Показывает найденных исполнителей в виде кнопок.
     */
    private void sendArtistResults(Long chatId, List<Artist> artists) {
        StringBuilder text = new StringBuilder("Вот что удалось найти 🎧\n"
                + "Выбери исполнителя:");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (Artist artist : artists) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText(artist.getName());
            button.setCallbackData("artist:" + artist.getId());

            List<InlineKeyboardButton> row = new ArrayList<>();
            row.add(button);
            rows.add(row);
        }

        markup.setKeyboard(rows);
        sendWithInlineKeyboard(chatId, text.toString(), markup);
    }

    /**
     * Обрабатывает нажатие на кнопку с исполнителем.
     */
    private void handleCallback(CallbackQuery callback) {
        String data = callback.getData();
        Long chatId = callback.getMessage().getChatId();

        try {
            AnswerCallbackQuery answer = new AnswerCallbackQuery();
            answer.setCallbackQueryId(callback.getId());
            execute(answer);

            if (data != null && data.startsWith("artist:")) {
                String artistId = data.substring("artist:".length());
                showArtistDetails(chatId, artistId);
            }

        } catch (TelegramApiException exception) {
            exception.printStackTrace();
        }
    }

    /**
     * Загружает и показывает подробную информацию об исполнителе.
     */
    private void showArtistDetails(Long chatId, String artistId) {
        try {
            Artist artist = musicService.getArtist(artistId);

            StringBuilder text = new StringBuilder();
            text.append("🎤 ").append(artist.getName()).append("\n\n");

            appendField(text, "Тип", artist.getType());
            appendField(text, "Страна", artist.getCountry());
            appendField(text, "Начало деятельности", artist.getBeginDate());
            appendField(text, "Окончание деятельности", artist.getEndDate());

            if (artist.getGenres().isEmpty()) {
                text.append("Жанры: нет данных\n");
            } else {
                text.append("Жанры: ")
                        .append(String.join(", ", artist.getGenres()))
                        .append("\n");
            }

            send(chatId, text.toString(), true);

        } catch (IOException | InterruptedException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            send(chatId, "Не удалось загрузить информацию об исполнителе. "
                    + "Попробуй позже.", true);
            exception.printStackTrace();
        }
    }

    private void appendField(StringBuilder text, String name, String value) {
        text.append(name).append(": ")
                .append(value == null ? "нет данных" : value)
                .append("\n");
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
            throw new IllegalStateException(
                    "Не удалось отправить сообщение в Telegram", exception);
        }
    }

    private void sendWithInlineKeyboard(Long chatId, String text,
                                        InlineKeyboardMarkup markup) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException exception) {
            throw new IllegalStateException(
                    "Не удалось отправить сообщение в Telegram", exception);
        }
    }
}
