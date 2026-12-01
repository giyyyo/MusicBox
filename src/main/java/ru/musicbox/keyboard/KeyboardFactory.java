package ru.musicbox.keyboard;

import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Создаёт клавиатуры главного меню.
 */
@Component
public class KeyboardFactory {

    public ReplyKeyboardMarkup mainMenu() {
        ReplyKeyboardMarkup markup = new ReplyKeyboardMarkup();
        List<KeyboardRow> rows = new ArrayList<>();

        KeyboardRow first = new KeyboardRow();
        first.add("🔎 Поиск музыки");
        first.add("📚 Моя коллекция");

        KeyboardRow second = new KeyboardRow();
        second.add("❤️ Любимые исполнители");
        second.add("ℹ️ Помощь");

        rows.add(first);
        rows.add(second);

        markup.setKeyboard(rows);
        markup.setResizeKeyboard(true);
        markup.setOneTimeKeyboard(false);
        return markup;
    }

    public ReplyKeyboardMarkup searchMenu() {
        ReplyKeyboardMarkup markup = new ReplyKeyboardMarkup();
        List<KeyboardRow> rows = new ArrayList<>();

        KeyboardRow first = new KeyboardRow();
        first.add("🎤 Исполнители");
        first.add("💿 Альбомы");

        KeyboardRow second = new KeyboardRow();
        second.add("🎵 Песни");
        second.add("⬅️ Главное меню");

        rows.add(first);
        rows.add(second);

        markup.setKeyboard(rows);
        markup.setResizeKeyboard(true);
        return markup;
    }

    public List<InlineKeyboardButton> inlineButtonRow(String title, String callbackData) {
        InlineKeyboardButton button = new InlineKeyboardButton();
        button.setText(title);
        button.setCallbackData(callbackData);

        List<InlineKeyboardButton> row = new ArrayList<>();
        row.add(button);
        return row;
    }
}
