package com.example.chatbot;

import com.example.chatbot.logic.*;
import com.example.chatbot.model.Question;
import com.example.chatbot.news.NewsSource;
import com.example.chatbot.news.NewsSourceFactory;
import com.example.chatbot.news.VkNewsSource;
import com.example.chatbot.questions.InMemoryQuestionRepository;
import com.example.chatbot.questions.QuestionFactory;
import com.example.chatbot.session.SessionManager;
import com.example.chatbot.session.UserSession;
import com.example.chatbot.telegram.TelegramBotHandler;
import com.example.chatbot.ui.ConsoleUserInterface;
import com.sun.net.httpserver.HttpServer;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.io.StringReader;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        List<Question> questions = QuestionFactory.CreateQuestions();
        InMemoryQuestionRepository repo = new InMemoryQuestionRepository(questions);
        AnswerChecker checker = new AnswerChecker();

        NewsSourceFactory factory = new NewsSourceFactory();
        NewsSource newsSource = factory.createCompositeSource();
        NewsBotService newsService = new NewsBotService(newsSource);
        SearchHelper searchHelper = new SearchHelper();
        LuceneSearchService luceneSearchService = new LuceneSearchService(searchHelper);
        DigestService digestService = new DigestService();
        AiService aiService = new AiService();
        DialogService dialogService = new DialogService(repo, checker, newsService, factory, luceneSearchService, digestService, aiService);
        SessionManager sessionManager = new SessionManager();

        // 1. HTTP для Render
        startHealthCheckServer();

        String mode = args.length > 0 ? args[0].toLowerCase() : "console";

        if (mode.equals("console")) {
            UserSession consoleSession = new UserSession("console-user");
            ConsoleUserInterface consoleUI = new ConsoleUserInterface(dialogService, consoleSession);
            consoleUI.start();

        } else if (mode.equals("tg")) {
            runTelegram(sessionManager, dialogService);

        } else if (mode.equals("all")) {
            Thread tgThread = new Thread(() -> runTelegram(sessionManager, dialogService));
            tgThread.setDaemon(true);
            tgThread.start();

            UserSession consoleSession = new UserSession("console-user");
            ConsoleUserInterface consoleUI = new ConsoleUserInterface(dialogService, consoleSession);
            consoleUI.start();

        } else {
            System.out.println("Неизвестный режим: " + mode);
            System.out.println("Доступно: console, tg, all");
        }
    }

    private static void startHealthCheckServer() {
        try {
            String portStr = System.getenv("PORT");
            int port = (portStr != null) ? Integer.parseInt(portStr) : 10000;

            HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

            server.createContext("/", exchange -> {
                String method = exchange.getRequestMethod();
                String response = "Bot is alive";

                if ("HEAD".equals(method)) {
                    exchange.sendResponseHeaders(200, -1);
                } else {
                    exchange.sendResponseHeaders(200, response.getBytes().length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(response.getBytes());
                    }
                }
                exchange.close();
            });

            server.setExecutor(null);
            server.start();
            System.out.println("Health check server started on port " + port);

        } catch (IOException e) {
            System.err.println("Не удалось запустить health check server: " + e.getMessage());
        }
    }

    private static void runTelegram(SessionManager sessionManager, DialogService dialogService) {
        try {
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(new TelegramBotHandler(sessionManager, dialogService));
            System.out.println("Telegram-бот запущен!");
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}