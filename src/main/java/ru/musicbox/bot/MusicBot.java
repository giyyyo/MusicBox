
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
import ru.musicbox.model.Album;
import ru.musicbox.model.Artist;
import ru.musicbox.model.Track;
import ru.musicbox.model.User;
import ru.musicbox.service.MusicService;
import ru.musicbox.service.UserService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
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

    private final Set<Long> waitingForAlbumQuery = ConcurrentHashMap.newKeySet();
    private final Set<Long> waitingForTrackQuery = ConcurrentHashMap.newKeySet();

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
            clearWaitingStates(telegramId);
            send(chatId, "Привет! Я MusicBox 🎧\n"
                    + "Здесь можно искать исполнителей, альбомы и песни, "
                    + "а также собирать свою музыкальную коллекцию.", true);

        } else if (text.equals("/help") || text.equals("ℹ️ Помощь")) {
            send(chatId, "Выбери действие в меню:\n"
                    + "🔎 Поиск музыки — поиск исполнителей, альбомов и песен.\n"
                    + "📚 Моя коллекция — сохранённая музыка.\n"
                    + "❤️ Любимые исполнители — твой список артистов.", true);

        } else if (text.equals("🔎 Поиск музыки")) {
            clearWaitingStates(telegramId);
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
            clearWaitingStates(telegramId);
            send(chatId, "Главное меню MusicBox 🎧", true);

        } else if (text.equals("🎤 Исполнители")) {
            clearWaitingStates(telegramId);
            waitingForArtistQuery.add(telegramId);
            send(chatId, "Введи название исполнителя или группы 🎤", false);

        } else if (text.equals("💿 Альбомы")) {
            clearWaitingStates(telegramId);
            waitingForAlbumQuery.add(telegramId);
            send(chatId, "Введи название альбома 💿", false);

        } else if (text.equals("🎵 Песни")) {
            clearWaitingStates(telegramId);
            waitingForTrackQuery.add(telegramId);
            send(chatId, "Введи название песни 🎵", false);

        } else if (waitingForArtistQuery.contains(telegramId)) {
            searchArtists(chatId, telegramId, text);

        } else if (waitingForAlbumQuery.contains(telegramId)) {
            searchAlbums(chatId, telegramId, text);

        } else if (waitingForTrackQuery.contains(telegramId)) {
            searchTracks(chatId, telegramId, text);

        } else {
            send(chatId, "Я пока не распознал команду. Используй кнопки меню или /help.", true);
        }
    }

    private void clearWaitingStates(Long telegramId) {
        waitingForArtistQuery.remove(telegramId);
        waitingForAlbumQuery.remove(telegramId);
        waitingForTrackQuery.remove(telegramId);
    }

    /**
     * Ищет исполнителей.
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
                send(chatId, "По запросу «" + query + "» ничего не найдено.", true);
                return;
            }

            sendArtistResults(chatId, artists);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    /**
     * Ищет альбомы по названию.
     */
    private void searchAlbums(Long chatId, Long telegramId, String query) {
        if (query.isBlank()) {
            send(chatId, "Название не должно быть пустым. Попробуй ещё раз.", false);
            return;
        }

        waitingForAlbumQuery.remove(telegramId);
        send(chatId, "Ищу альбомы... 🔎", false);

        try {
            List<Album> albums = musicService.searchAlbums(query);

            if (albums.isEmpty()) {
                send(chatId, "По запросу «" + query + "» альбомы не найдены.", true);
                return;
            }

            sendAlbumResults(chatId, albums);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    /**
     * Ищет песни по названию.
     */
    private void searchTracks(Long chatId, Long telegramId, String query) {
        if (query.isBlank()) {
            send(chatId, "Название не должно быть пустым. Попробуй ещё раз.", false);
            return;
        }

        waitingForTrackQuery.remove(telegramId);
        send(chatId, "Ищу песни... 🔎", false);

        try {
            List<Track> tracks = musicService.searchTracks(query);

            if (tracks.isEmpty()) {
                send(chatId, "По запросу «" + query + "» песни не найдены.", true);
                return;
            }

            sendTrackResults(chatId, tracks);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    private void sendArtistResults(Long chatId, List<Artist> artists) {
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (Artist artist : artists) {
            rows.add(createButtonRow(
                    artist.getName(),
                    "artist:" + artist.getId()
            ));
        }

        markup.setKeyboard(rows);
        sendWithInlineKeyboard(chatId,
                "Вот что удалось найти 🎧\nВыбери исполнителя:", markup);
    }

    private void sendAlbumResults(Long chatId, List<Album> albums) {
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (Album album : albums) {
            String title = album.getTitle();

            if (album.getReleaseYear() != null) {
                title += " (" + album.getReleaseYear() + ")";
            }

            rows.add(createButtonRow(title, "album:" + album.getId()));
        }

        markup.setKeyboard(rows);
        sendWithInlineKeyboard(chatId,
                "Найденные альбомы 💿\nВыбери альбом:", markup);
    }

    private void sendTrackResults(Long chatId, List<Track> tracks) {
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (Track track : tracks) {
            rows.add(createButtonRow(
                    track.getTitle(),
                    "track:" + track.getId()
            ));
        }

        markup.setKeyboard(rows);
        sendWithInlineKeyboard(chatId,
                "Найденные песни 🎵\nВыбери композицию:", markup);
    }

    /**
     * Показывает информацию об исполнителе и кнопку его альбомов.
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

            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            markup.setKeyboard(List.of(
                    createButtonRow("💿 Альбомы исполнителя",
                            "artistAlbums:" + artistId)
            ));

            sendWithInlineKeyboard(chatId, text.toString(), markup);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    /**
     * Загружает альбомы выбранного исполнителя.
     */
    private void showArtistAlbums(Long chatId, String artistId) {
        try {
            List<Album> albums = musicService.getArtistAlbums(artistId);

            if (albums.isEmpty()) {
                send(chatId, "У этого исполнителя пока не удалось найти альбомы.", false);
                return;
            }

            sendAlbumResults(chatId, albums);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    /**
     * Показывает альбом и список его композиций.
     */
    private void showAlbumDetails(Long chatId, String albumId) {
        try {
            Album album = musicService.getAlbum(albumId);

            StringBuilder text = new StringBuilder();
            text.append("💿 ").append(album.getTitle()).append("\n\n");

            appendField(text, "Исполнитель", album.getArtistName());
            appendField(text, "Год выпуска",
                    album.getReleaseYear() == null
                            ? null : album.getReleaseYear().toString());

            List<Track> tracks = album.getTracks();

            if (tracks.isEmpty()) {
                text.append("\nСписок композиций пока недоступен.");
                send(chatId, text.toString(), false);
                return;
            }

            text.append("\n🎵 Композиции:");

            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            for (int i = 0; i < tracks.size(); i++) {
                Track track = tracks.get(i);

                text.append("\n").append(i + 1).append(". ")
                        .append(track.getTitle());

                rows.add(createButtonRow(
                        track.getTitle(),
                        "track:" + track.getId()
                ));
            }

            markup.setKeyboard(rows);
            sendWithInlineKeyboard(chatId, text.toString(), markup);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    /**
     * Показывает подробную информацию о песне.
     */
    private void showTrackDetails(Long chatId, String trackId) {
        try {
            Track track = musicService.getTrack(trackId);

            StringBuilder text = new StringBuilder();
            text.append("🎵 ").append(track.getTitle()).append("\n\n");

            appendField(text, "Исполнитель", track.getArtistName());
            appendField(text, "Альбом", track.getAlbumName());
            appendField(text, "Длительность", track.getFormattedDuration());

            send(chatId, text.toString(), false);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    /**
     * Обрабатывает нажатия на inline-кнопки.
     */
    private void handleCallback(CallbackQuery callback) {
        String data = callback.getData();
        Long chatId = callback.getMessage().getChatId();

        try {
            AnswerCallbackQuery answer = new AnswerCallbackQuery();
            answer.setCallbackQueryId(callback.getId());
            execute(answer);

            if (data == null) {
                return;
            }

            if (data.startsWith("artistAlbums:")) {
                showArtistAlbums(chatId,
                        data.substring("artistAlbums:".length()));

            } else if (data.startsWith("artist:")) {
                showArtistDetails(chatId,
                        data.substring("artist:".length()));

            } else if (data.startsWith("album:")) {
                showAlbumDetails(chatId,
                        data.substring("album:".length()));

            } else if (data.startsWith("track:")) {
                showTrackDetails(chatId,
                        data.substring("track:".length()));
            }

        } catch (TelegramApiException exception) {
            exception.printStackTrace();
        }
    }

    private List<InlineKeyboardButton> createButtonRow(
            String title, String callbackData) {

        InlineKeyboardButton button = new InlineKeyboardButton();
        button.setText(title);
        button.setCallbackData(callbackData);

        List<InlineKeyboardButton> row = new ArrayList<>();
        row.add(button);
        return row;
    }

    private void appendField(StringBuilder text, String name, String value) {
        text.append(name).append(": ")
                .append(value == null ? "нет данных" : value)
                .append("\n");
    }

    private void handleApiError(Long chatId, Exception exception) {
        if (exception instanceof InterruptedException) {
            Thread.currentThread().interrupt();
        }

        send(chatId, "Не удалось загрузить информацию. "
                + "Возможно, MusicBrainz временно недоступен. Попробуй позже.", true);

        exception.printStackTrace();
    }

    private void send(Long chatId, String text, boolean mainMenu) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);

        if (mainMenu) {
            message.setReplyMarkup(keyboardFactory.mainMenu());
        }

        try {
            execute(message);
        } catch (TelegramApiException exception) {
            throw new IllegalStateException(
                    "Не удалось отправить сообщение в Telegram", exception);
        }
    }

    private void send(Long chatId, String text, boolean mainMenu,
                      boolean searchMenu) {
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