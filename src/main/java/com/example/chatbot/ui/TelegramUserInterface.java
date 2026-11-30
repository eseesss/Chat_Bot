package com.example.chatbot.ui;

import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import com.example.chatbot.model.NewsItem;
import org.telegram.telegrambots.meta.api.methods.send.SendMediaGroup;
import org.telegram.telegrambots.meta.api.objects.media.InputMediaPhoto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TelegramUserInterface implements UserInterface {

    private final AbsSender bot;
    private final String chatId;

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
        editMessageText.setReplyMarkup(keyboard);
        try {
            bot.execute(editMessageText);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    public  void sendMediaGroup(List<NewsItem> newsList){
        if (newsList == null || newsList.isEmpty()){
            showMessage("Новостей для сводки пока нет.");
            return;
        }
        List<InputMediaPhoto> mediaList = new ArrayList<>();
        for (int i=0; i < newsList.size(); i++){
            NewsItem news = newsList.get(i);
            InputMediaPhoto media = new InputMediaPhoto(news.imageUrl());
            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            InlineKeyboardMarkup button = new InlineKeyboardButton();
            button.setText("\uD83D\uDCD6 Читать новость " + (i + 1));
            button.setUrl(news.url());
            markup.setKeyboard(Collections.singletonList(Collections.singletonList(button)));
            media.setReplyMarkup(markup);
            if (i == 0) {
                media.setCaption("🔥 Бум-новости недели (Топ-4):");
            }
            mediaList.add(media);
        }
        SendMediaGroup  sendMediaGroup = new SendMediaGroup(chatId, mediaList);
        try {
            bot.execute(sendMediaGroup);
        } catch (TelegramApiException e) {
            e.printStackTrace();
            showMessage("Ошибка при отправке альбома: " + e.getMessage());
        }
    }

    @Override
    public String readInput() {
        // В Тг мы не ждем ввод, поэтому возвращаем пустую строку
        return "";
    }
}