package com.example.chatbot.ui;

import com.example.chatbot.logic.StabilityImageService;
import com.example.chatbot.model.NewsItem;
import org.telegram.telegrambots.meta.api.methods.send.SendMediaGroup;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.media.InputMedia;
import org.telegram.telegrambots.meta.api.objects.media.InputMediaPhoto;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

public class TelegramUserInterface implements UserInterface {

    private final AbsSender bot;
    private final String chatId;
    private final StabilityImageService stabilityImageService = new StabilityImageService();

    public TelegramUserInterface(AbsSender bot, String chatId) {
        this.bot = bot;
        this.chatId = chatId;
    }

    @Override
    public void showMessage(String message) {
        SendMessage sendMessage = new SendMessage();
        sendMessage.setChatId(chatId);
        sendMessage.setText(message);
        try {
            bot.execute(sendMessage);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    //метод ИСПОЛЬЗУЕТСЯ в TelegramBotHandler при обработке команды /news
    public void sendMessageWithKeyboard(String text, InlineKeyboardMarkup keyboard) {
        SendMessage sendMessage = new SendMessage();
        sendMessage.setChatId(chatId);
        sendMessage.setText(text);
        sendMessage.setReplyMarkup(keyboard);
        try {
            bot.execute(sendMessage);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    // Редактирование сообщения
    public void editMessage(Integer messageId, String newText, InlineKeyboardMarkup keyboard) {
        EditMessageText editMessageText = new EditMessageText();
        editMessageText.setChatId(chatId);
        editMessageText.setMessageId(messageId);
        editMessageText.setText(newText);

        if (keyboard != null) {
            editMessageText.setReplyMarkup(keyboard);
        }

        try {
            bot.execute(editMessageText);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    public void sendMediaGroup(List<NewsItem> newsList) {
        if (newsList == null || newsList.isEmpty()) {
            showMessage("Новостей для сводки пока нет.");
            return;
        }

        List<InputMedia> mediaList = new ArrayList<>();
        showMessage("⏳ Формирую «Бум-неделю»...");

        // 1. Подготовка картинок
        for (int i = 0; i < newsList.size(); i++) {
            NewsItem news = newsList.get(i);

            // Если есть реальное фото из ВК — скачиваем его сами
            if (news.imageUrl() != null && !news.imageUrl().isBlank()) {
                try {
                    java.net.URL url = new java.net.URL(news.imageUrl());
                    java.io.InputStream in = url.openStream();
                    byte[] imageBytes = in.readAllBytes();
                    in.close();

                    InputMediaPhoto media = new InputMediaPhoto();
                    media.setMedia(new ByteArrayInputStream(imageBytes), "vk_photo_" + i + ".jpg");
                    if (i == 0) media.setCaption("🔥 Бум-новости недели (Топ-4):");
                    mediaList.add(media);
                } catch (Exception e) {
                    System.err.println("Не удалось скачать фото из ВК: " + e.getMessage());
                    String fallbackUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ac/No_image_available.svg/600px-No_image_available.svg.png";
                    InputMediaPhoto media = new InputMediaPhoto(fallbackUrl);
                    if (i == 0) media.setCaption("🔥 Бум-новости недели (Топ-4):");
                    mediaList.add(media);
                }
            }
            // Если фото нет — рисуем карточку
            else {
                try {
                    byte[] imageBytes = stabilityImageService.generateImage(news.title());
                    InputMediaPhoto media = new InputMediaPhoto();
                    media.setMedia(new ByteArrayInputStream(imageBytes), "ai_news_" + i + ".jpg");
                    if (i == 0) media.setCaption("🔥 Бум-новости недели (Топ-4):\n🖼 Иллюстрации подобраны автоматически");
                    mediaList.add(media);
                } catch (Exception e) {
                    String fallbackUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ac/No_image_available.svg/600px-No_image_available.svg.png";
                    InputMediaPhoto media = new InputMediaPhoto(fallbackUrl);
                    if (i == 0) media.setCaption("🔥 Бум-новости недели (Топ-4):");
                    mediaList.add(media);
                }
            }
        }
        if (mediaList.isEmpty()) {
            showMessage("Не удалось подготовить картинки для сводки.");
            return;
        }
        List<List<InlineKeyboardButton>> buttonRows = new ArrayList<>();
        List<InlineKeyboardButton> currentRow = new ArrayList<>();
        String[] numberEmojis = {"1️⃣", "2️⃣", "3️⃣", "4️⃣"};

        for (int i = 0; i < newsList.size(); i++) {
            NewsItem news = newsList.get(i);

            InlineKeyboardButton button = new InlineKeyboardButton();
            String title = news.title();
            if (title.length() > 18) {
                title = title.substring(0, 16).trim() + "...";
            }
            String prefix = (i < numberEmojis.length) ? numberEmojis[i] + " " : "📖 ";
            button.setText(prefix + title);
            button.setUrl(news.url());

            currentRow.add(button);

            if (currentRow.size() == 2 || i == newsList.size() - 1) {
                buttonRows.add(currentRow);
                currentRow = new ArrayList<>();
            }
        }

        InlineKeyboardButton backButton = new InlineKeyboardButton();
        backButton.setText("⬅️ Назад");
        backButton.setCallbackData("universal_back");
        List<InlineKeyboardButton> backRow = new ArrayList<>();
        backRow.add(backButton);
        buttonRows.add(backRow);

        // 3. Отправка
        SendMediaGroup sendMediaGroup = new SendMediaGroup(chatId, mediaList);
        try {
            bot.execute(sendMediaGroup);

            SendMessage message = new SendMessage();
            message.setChatId(chatId);
            message.setText("Выберите новость для чтения:");
            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            markup.setKeyboard(buttonRows);
            message.setReplyMarkup(markup);
            bot.execute(message);

        } catch (TelegramApiException e) {
            e.printStackTrace();
            showMessage("Ошибка при отправке альбома: " + e.getMessage());
        }
    }

    @Override
    public String readInput() {
        return "";
    }
}