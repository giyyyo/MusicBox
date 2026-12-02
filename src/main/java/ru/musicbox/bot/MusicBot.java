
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

    private final Set<Long> waitingForAlbumQuery = ConcurrentHashMap.newKeySet();
    private final Set<Long> waitingForTrackQuery = ConcurrentHashMap.newKeySet();
    // Сохранённые результаты поиска исполнителей для каждого чата.
    private final Map<Long, List<Artist>> artistSearchResults =
            new ConcurrentHashMap<>();
    // Сохранённые результаты поиска альбомов для каждого чата.
    private final Map<Long, List<Album>> albumSearchResults =
            new ConcurrentHashMap<>();
    // Имена исполнителей по их ID.
    private final Map<String, String> artistNamesById =
            new ConcurrentHashMap<>();

    // Имена исполнителей для найденных альбомов.
    private final Map<String, String> albumArtistNamesById =
            new ConcurrentHashMap<>();

    // Количество исполнителей и альбомов на одной странице.
    private static final int ARTISTS_PER_PAGE = 10;
    private static final int ALBUMS_PER_PAGE = 10;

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

        userService.getOrCreate(telegramId, username);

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
            showMyCollection(chatId, telegramId);

        } else if (text.equals("❤️ Любимые исполнители")) {
            showFavoriteArtists(chatId, telegramId);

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

            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            for (Track track : tracks) {
                String title = track.getTitle();

                if (track.getArtistName() != null) {
                    title += " — " + track.getArtistName();
                }

                rows.add(keyboardFactory.inlineButtonRow(
                        title,
                        "track:" + track.getId()
                ));
            }

            markup.setKeyboard(rows);

            sendWithInlineKeyboard(
                    chatId,
                    "Найденные песни 🎵\nВыбери композицию:",
                    markup
            );

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    private void sendArtistResults(Long chatId, List<Artist> artists) {
        artistSearchResults.put(chatId, artists);
        showArtistPage(chatId, 0);
    }

    /**
     * Показывает страницу со списком исполнителей.
     */
    private void showArtistPage(Long chatId, int page) {
        List<Artist> artists = artistSearchResults.get(chatId);

        if (artists == null || artists.isEmpty()) {
            send(chatId, "Список исполнителей не найден. Попробуй выполнить поиск заново.", false);
            return;
        }

        int totalPages = (int) Math.ceil(
                (double) artists.size() / ARTISTS_PER_PAGE
        );

        if (page < 0 || page >= totalPages) {
            return;
        }

        int start = page * ARTISTS_PER_PAGE;
        int end = Math.min(start + ARTISTS_PER_PAGE, artists.size());

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (int i = start; i < end; i++) {
            Artist artist = artists.get(i);

            rows.add(keyboardFactory.inlineButtonRow(
                    artist.getName(),
                    "artist:" + artist.getId()
            ));
        }

        if (totalPages > 1) {
            List<InlineKeyboardButton> navigationRow = new ArrayList<>();

            if (page > 0) {
                InlineKeyboardButton previous = new InlineKeyboardButton();
                previous.setText("⬅️ Назад");
                previous.setCallbackData("artistPage:" + (page - 1));
                navigationRow.add(previous);
            }

            if (page < totalPages - 1) {
                InlineKeyboardButton next = new InlineKeyboardButton();
                next.setText("Далее ➡️");
                next.setCallbackData("artistPage:" + (page + 1));
                navigationRow.add(next);
            }

            rows.add(navigationRow);
        }

        markup.setKeyboard(rows);

        String text = "Найденные исполнители 🎧\n"
                + "Страница " + (page + 1) + " из " + totalPages
                + "\nВыбери исполнителя:";

        sendWithInlineKeyboard(chatId, text, markup);
    }

    private void sendAlbumResults(Long chatId, List<Album> albums) {
        albumSearchResults.put(chatId, albums);
        showAlbumPage(chatId, 0);
    }

    /**
     * Показывает страницу со списком альбомов.
     */
    private void showAlbumPage(Long chatId, int page) {

        List<Album> albums = albumSearchResults.get(chatId);

        if (albums == null || albums.isEmpty()) {
            send(chatId, "Список альбомов не найден. Попробуй выполнить поиск заново.", false);
            return;
        }

        int totalPages = (int) Math.ceil(
                (double) albums.size() / ALBUMS_PER_PAGE
        );

        if (page < 0 || page >= totalPages) {
            return;
        }

        int start = page * ALBUMS_PER_PAGE;
        int end = Math.min(start + ALBUMS_PER_PAGE, albums.size());

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (int i = start; i < end; i++) {
            Album album = albums.get(i);

            String title = album.getTitle();

            String artistName = album.getArtistName();

            if (artistName == null) {
                artistName = albumArtistNamesById.get(album.getId());
            }

            if (artistName != null) {
                title += " — " + artistName;
            }

            if (album.getReleaseYear() != null) {
                title += " (" + album.getReleaseYear() + ")";
            }

            if (artistName != null) {
                albumArtistNamesById.put(album.getId(), artistName);
            }

            rows.add(keyboardFactory.inlineButtonRow(
                    title,
                    "album:" + album.getId()
            ));
        }

        // Кнопки переключения страниц.
        if (totalPages > 1) {
            List<InlineKeyboardButton> navigationRow = new ArrayList<>();

            if (page > 0) {
                InlineKeyboardButton previous = new InlineKeyboardButton();
                previous.setText("⬅️ Назад");
                previous.setCallbackData("albumPage:" + (page - 1));
                navigationRow.add(previous);
            }

            if (page < totalPages - 1) {
                InlineKeyboardButton next = new InlineKeyboardButton();
                next.setText("Далее ➡️");
                next.setCallbackData("albumPage:" + (page + 1));
                navigationRow.add(next);
            }

            rows.add(navigationRow);
        }

        markup.setKeyboard(rows);

        String text = "Найденные альбомы 💿\n"
                + "Страница " + (page + 1) + " из " + totalPages
                + "\nВыбери альбом:";

        sendWithInlineKeyboard(chatId, text, markup);
    }



    /**
     * Показывает информацию об исполнителе и кнопку его альбомов.
     */
    private void showArtistDetails(Long chatId, Long telegramId, String artistId) {
        try {
            Artist artist = musicService.getArtist(artistId);
            artistNamesById.put(artistId, artist.getName());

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

            String favoriteButtonText = userService.isFavoriteArtist(
                    telegramId, artistId)
                    ? "💔 Удалить из любимых"
                    : "❤️ Добавить в любимые";

            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            rows.add(keyboardFactory.inlineButtonRow(
                    favoriteButtonText,
                    "favoriteArtist:" + artistId
            ));

            rows.add(keyboardFactory.inlineButtonRow(
                    "💿 Альбомы исполнителя",
                    "artistAlbums:" + artistId
            ));

            markup.setKeyboard(rows);

            sendWithInlineKeyboard(chatId, text.toString(), markup);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }


    /**
     * Добавляет исполнителя в избранное или удаляет его оттуда.
     */
    private void toggleFavoriteArtist(Long chatId, Long telegramId,
                                      String artistId) {

        if (userService.isFavoriteArtist(telegramId, artistId)) {
            userService.removeFavoriteArtist(telegramId, artistId);
            send(chatId, "Исполнитель удалён из любимых 💔", false);
        } else {
            userService.addFavoriteArtist(telegramId, artistId);
            send(chatId, "Исполнитель добавлен в любимые ❤️", false);
        }

        showArtistDetails(chatId, telegramId, artistId);
    }

    /**
     * Показывает список любимых исполнителей пользователя.
     */
    private void showFavoriteArtists(Long chatId, Long telegramId) {
        Set<String> artistIds = userService.getFavoriteArtistIds(telegramId);

        if (artistIds.isEmpty()) {
            send(chatId, "У тебя пока нет любимых исполнителей ❤️\n"
                    + "Найди исполнителя и добавь его в избранное!", true);
            return;
        }

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        try {
            for (String artistId : artistIds) {
                Artist artist = musicService.getArtist(artistId);

                artistNamesById.put(artistId, artist.getName());

                rows.add(keyboardFactory.inlineButtonRow(
                        artist.getName(),
                        "artist:" + artistId
                ));
            }

            markup.setKeyboard(rows);

            sendWithInlineKeyboard(
                    chatId,
                    "❤️ Твои любимые исполнители:",
                    markup
            );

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

            String artistName = artistNamesById.get(artistId);

            // Добавляем имя исполнителя к альбомам,
            // если MusicBrainz не вернул его самостоятельно.
            List<Album> updatedAlbums = new ArrayList<>();

            for (Album album : albums) {
                String name = album.getArtistName() != null
                        ? album.getArtistName()
                        : artistName;

                updatedAlbums.add(new Album(
                        album.getId(),
                        album.getReleaseId(),
                        album.getTitle(),
                        artistId,
                        name,
                        album.getReleaseYear(),
                        album.getTracks()
                ));
            }

            sendAlbumResults(chatId, updatedAlbums);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }

    /**
     * Добавляет альбом в коллекцию или удаляет его оттуда.
     */
    private void toggleSavedAlbum(Long chatId, Long telegramId,
                                  String albumId) {

        if (userService.isAlbumSaved(telegramId, albumId)) {
            userService.removeAlbum(telegramId, albumId);
            send(chatId, "Альбом удалён из коллекции 💔", false);
        } else {
            userService.addAlbum(telegramId, albumId);
            send(chatId, "Альбом добавлен в коллекцию ❤️", false);
        }

        showAlbumDetails(chatId, telegramId, albumId);
    }

    /**
     * Добавляет песню в коллекцию или удаляет её оттуда.
     */
    private void toggleSavedTrack(Long chatId, Long telegramId,
                                  String trackId) {

        if (userService.isTrackSaved(telegramId, trackId)) {
            userService.removeTrack(telegramId, trackId);
            send(chatId, "Песня удалена из коллекции 💔", false);
        } else {
            userService.addTrack(telegramId, trackId);
            send(chatId, "Песня добавлена в коллекцию ❤️", false);
        }

        showTrackDetails(chatId, telegramId, trackId);
    }

    /**
     * Показывает сохранённые альбомы и песни пользователя.
     */
    private void showMyCollection(Long chatId, Long telegramId) {
        Set<String> albumIds = userService.getAlbumIds(telegramId);
        Set<String> trackIds = userService.getTrackIds(telegramId);

        if (albumIds.isEmpty() && trackIds.isEmpty()) {
            send(chatId, "Твоя коллекция пока пуста 📚\n"
                            + "Найди альбом или песню и добавь их сюда!",
                    true);
            return;
        }

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        StringBuilder text = new StringBuilder("📚 Твоя музыкальная коллекция:\n");

        try {
            if (!albumIds.isEmpty()) {
                text.append("\n💿 Альбомы:");

                for (String albumId : albumIds) {
                    Album album = musicService.getAlbum(albumId);

                    String title = album.getTitle();

                    if (album.getArtistName() != null) {
                        title += " — " + album.getArtistName();
                    }

                    rows.add(keyboardFactory.inlineButtonRow(
                            "💿 " + title,
                            "album:" + albumId
                    ));
                }
            }

            if (!trackIds.isEmpty()) {
                text.append("\n\n🎵 Песни:");

                for (String trackId : trackIds) {
                    Track track = musicService.getTrack(trackId);

                    String title = track.getTitle();

                    if (track.getArtistName() != null) {
                        title += " — " + track.getArtistName();
                    }

                    rows.add(keyboardFactory.inlineButtonRow(
                            "🎵 " + title,
                            "track:" + trackId
                    ));
                }
            }

            markup.setKeyboard(rows);

            sendWithInlineKeyboard(
                    chatId,
                    text.toString(),
                    markup
            );

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }




    /**
     * Показывает альбом и список его композиций.
     */
    private void showAlbumDetails(Long chatId, Long telegramId,
                                  String albumId) {
        try {
            Album album = musicService.getAlbum(albumId);

            StringBuilder text = new StringBuilder();
            text.append("💿 ").append(album.getTitle()).append("\n\n");

            String artistName = album.getArtistName();

            if (artistName == null) {
                artistName = albumArtistNamesById.get(albumId);
            }

            appendField(text, "Исполнитель", artistName);
            appendField(text, "Год выпуска",
                    album.getReleaseYear() == null
                            ? null : album.getReleaseYear().toString());

            List<Track> tracks = album.getTracks();

            if (tracks.isEmpty()) {
                text.append("\nСписок композиций пока недоступен.");
            } else {
                text.append("\n🎵 Композиции:");

                for (int i = 0; i < tracks.size(); i++) {
                    Track track = tracks.get(i);

                    text.append("\n").append(i + 1).append(". ")
                            .append(track.getTitle());
                }
            }

            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            String saveButtonText = userService.isAlbumSaved(
                    telegramId, albumId)
                    ? "💔 Удалить из коллекции"
                    : "❤️ Добавить в коллекцию";

            rows.add(keyboardFactory.inlineButtonRow(
                    saveButtonText,
                    "albumCollection:" + albumId
            ));

            for (Track track : tracks) {
                rows.add(keyboardFactory.inlineButtonRow(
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
    private void showTrackDetails(Long chatId, Long telegramId,
                                  String trackId) {
        try {
            Track track = musicService.getTrack(trackId);

            StringBuilder text = new StringBuilder();
            text.append("🎵 ").append(track.getTitle()).append("\n\n");

            appendField(text, "Исполнитель", track.getArtistName());
            appendField(text, "Альбом", track.getAlbumName());
            appendField(text, "Длительность", track.getFormattedDuration());

            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();

            String saveButtonText = userService.isTrackSaved(
                    telegramId, trackId)
                    ? "💔 Удалить из коллекции"
                    : "❤️ Добавить в коллекцию";

            rows.add(keyboardFactory.inlineButtonRow(
                    saveButtonText,
                    "trackCollection:" + trackId
            ));

            markup.setKeyboard(rows);

            sendWithInlineKeyboard(chatId, text.toString(), markup);

        } catch (IOException | InterruptedException exception) {
            handleApiError(chatId, exception);
        }
    }


    /**
     * Обрабатывает нажатия на inline-кнопки.
     */
    private void handleCallback(CallbackQuery callback) {
        if (callback == null || callback.getMessage() == null
                || callback.getFrom() == null) {
            return;
        }

        String data = callback.getData();
        Long chatId = callback.getMessage().getChatId();

        try {
            AnswerCallbackQuery answer = new AnswerCallbackQuery();
            answer.setCallbackQueryId(callback.getId());
            execute(answer);

            if (data == null) {
                return;
            }

            if (data.startsWith("favoriteArtist:")) {
                toggleFavoriteArtist(
                        chatId,
                        callback.getFrom().getId(),
                        data.substring("favoriteArtist:".length())
                );

            } else if (data.startsWith("albumCollection:")) {
                toggleSavedAlbum(
                        chatId,
                        callback.getFrom().getId(),
                        data.substring("albumCollection:".length())
                );

            } else if (data.startsWith("trackCollection:")) {
                toggleSavedTrack(
                        chatId,
                        callback.getFrom().getId(),
                        data.substring("trackCollection:".length())
                );

            } else if (data.startsWith("artistAlbums:")) {
                showArtistAlbums(chatId,
                        data.substring("artistAlbums:".length()));

            } else if (data.startsWith("artist:")) {
                showArtistDetails(
                        chatId,
                        callback.getFrom().getId(),
                        data.substring("artist:".length())
                );

            } else if (data.startsWith("artistPage:")) {
                int page = Integer.parseInt(
                        data.substring("artistPage:".length())
                );
                showArtistPage(chatId, page);

            } else if (data.startsWith("albumPage:")) {
                int page = Integer.parseInt(
                        data.substring("albumPage:".length())
                );
                showAlbumPage(chatId, page);

            } else if (data.startsWith("album:")) {
                showAlbumDetails(
                        chatId,
                        callback.getFrom().getId(),
                        data.substring("album:".length())
                );

            } else if (data.startsWith("track:")) {
                showTrackDetails(
                        chatId,
                        callback.getFrom().getId(),
                        data.substring("track:".length())
                );
            }

        } catch (TelegramApiException exception) {
            exception.printStackTrace();
        } catch (NumberFormatException exception) {
            System.err.println("Получен некорректный номер страницы альбомов: "
                    + callback.getData());
        }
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
        send(chatId, text, mainMenu, false);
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