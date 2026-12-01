# MusicBox

Учебный Telegram-бот на Java для поиска музыкальной информации через MusicBrainz.

## Требования
- JDK 17
- Gradle (используется Gradle Wrapper, если он добавлен через IntelliJ IDEA)
- Telegram bot token

## Переменные окружения
Перед запуском задайте:
- `TELEGRAM_BOT_NAME` — username бота без `@`
- `TELEGRAM_BOT_TOKEN` — токен, выданный BotFather

Не публикуйте токен в GitHub.

## Запуск
В IntelliJ IDEA задайте переменные окружения в Run Configuration и запустите `ru.musicbox.Main`.

Первая версия хранит коллекции в оперативной памяти. После перезапуска приложения они очищаются.
