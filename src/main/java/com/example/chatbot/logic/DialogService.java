package com.example.chatbot.logic;

import com.example.chatbot.model.NewsItem;
import com.example.chatbot.model.Question;
import com.example.chatbot.news.*;
import com.example.chatbot.questions.QuestionProvider;
import com.example.chatbot.session.UserSession;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class DialogService {

    private static final String HELP_COMMAND = "\\help";

    private final QuestionProvider questionProvider;
    private final AnswerChecker answerChecker;
    private final NewsBotService newsBotService;
    private final NewsSourceFactory newsSourceFactory;
    private final LuceneSearchService luceneSearchService;
    private final DigestService digestService;
    private final SentimentAnalyzer sentimentAnalyzer;
    private final AiService aiService;

    public DialogService(QuestionProvider questionProvider,
                         AnswerChecker answerChecker,
                         NewsBotService newsBotService,
                         NewsSourceFactory newsSourceFactory,
                         LuceneSearchService luceneSearchService,
                         DigestService digestService,
                         AiService aiService) {
        Set<String> stems = new HashSet<>();
        try (InputStream is = getClass().getResourceAsStream("/sentiment/negative-stems.txt")) {
            if (is != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    stems = reader.lines()
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .map(String::toLowerCase)
                            .collect(Collectors.toSet());
                }
            }
        } catch (Exception e) {
            System.out.println("Ошибка загрузки словаря: " + e.getMessage());
        }
        this.sentimentAnalyzer = new LuceneSentimentAnalyzer(stems);
        this.questionProvider = questionProvider;
        this.answerChecker = answerChecker;
        this.newsBotService = newsBotService;
        this.newsSourceFactory = newsSourceFactory;
        this.luceneSearchService = luceneSearchService;
        this.digestService = digestService;
        this.aiService = aiService;
    }

    public String processInput(String input, UserSession session) {
        String trimmed = input.trim();

        if (trimmed.equals("/back")) {
            return handleBack(session);
        }

        if (session.getPendingStep() == UserSession.PendingStep.WAITING_SOURCE) {
            return handleSourceChoice(trimmed, session);
        }
        if (session.getPendingStep() == UserSession.PendingStep.WAITING_FILTER) {
            return handleFilterChoice(trimmed, session);
        }
        if (session.getPendingStep() == UserSession.PendingStep.WAITING_SEARCH) {
            session.setPendingStep(UserSession.PendingStep.NONE);
            return searchNews(trimmed, session);
        }

        if (session.getPendingStep() == UserSession.PendingStep.WAITING_AI) {
            String prompt = trimmed;
            boolean isNewsRelated = false;

            try {
                int newsNumber = Integer.parseInt(trimmed) - 1;
                List<NewsItem> lastNews = session.getLastViewedNews();
                if (lastNews != null && newsNumber >= 0 && newsNumber < lastNews.size()) {
                    NewsItem selectedNews = lastNews.get(newsNumber);
                    return aiService.askAi("Объясни суть этой новости простыми словами, в 2-3 предложениях. Не пересказывай текст дословно:\n\n" + selectedNews.title() + ". " + selectedNews.text());
                }
            } catch (NumberFormatException e) {
            }

            String lower = trimmed.toLowerCase();
            if (lower.contains("новост") || lower.contains("объясн")
                    || lower.contains("суть") || lower.contains("кратк")
                    || lower.contains("конспект") || lower.contains("расскаж")
                    || lower.contains("содержан") || lower.contains("о чем")) {
                isNewsRelated = true;
            }

            if (!isNewsRelated) {
                return "🤖 Я могу объяснять только новости из списка.\n\n" +
                        "Напишите номер новости (1-5) или задайте вопрос вроде «Объясни эти новости».";
            }

            return aiService.explainNews(prompt, session.getLastViewedNews());
        }

        if (trimmed.equals("/start") || trimmed.equals("/help")) {
            return getMainMenuText();
        }

        if (trimmed.equals("/victorina")) {
            return startDialog(session);
        }

        if (trimmed.equals("/news")) {
            session.setPendingStep(UserSession.PendingStep.WAITING_SOURCE);
            return "Выберите источник новостей:\n" +
                    "1 — РИА Новости\n" +
                    "2 — Интерфакс\n" +
                    "3 — Lenta.ru";
        }

        if (trimmed.startsWith("/search ")) {
            String keyword = trimmed.substring(8).trim();
            if (keyword.isEmpty()) {
                return "Пожалуйста, введите слово для поиска. Пример: /search спорт";
            }
            return searchNews(keyword, session);
        }

        if (trimmed.equals("/more")) {
            return getMoreNews(session);
        }

        if (trimmed.equals("/digest")){
            List<NewsItem> top = getDigestNews(session);
            if (top.isEmpty()) return "Нет новостей для сводки";
            StringBuilder sb = new StringBuilder("🔥 Бум-новости недели:\n\n");
            for (NewsItem item : top) {
                sb.append("🔹 ").append(item.title()).append("\n").append(item.url()).append("\n\n");
            }
            return sb.toString();
        }

        if (trimmed.equals("/ai")) {
            return processCallback("explain_news", session);
        }

        return processAnswer(trimmed, session);
    }

    public String processCallback(String callbackData, UserSession session) {
        switch (callbackData) {
            case "menu_news":
                session.setPendingStep(UserSession.PendingStep.WAITING_SOURCE);
                return "Выберите источник новостей:";
            case "menu_victorina":
                session.setPendingStep(UserSession.PendingStep.NONE);
                return startDialog(session);
            case "menu_search":
                session.setPendingStep(UserSession.PendingStep.WAITING_SEARCH);
                return "Введите слово для поиска (например: спорт):";
            case "source_ria", "source_interfax", "source_lenta":
                session.setCurrentSource(callbackData);
                session.setPendingStep(UserSession.PendingStep.VIEWING_NEWS);
                return getNewsForSource(session.getCurrentSource(), session);
            case "filter_sentiment":
                session.setCurrentFilter(new SentimentFilter(this.sentimentAnalyzer));
                session.setPendingStep(UserSession.PendingStep.NONE);
                return "✅ Выбран режим «Только хорошие».\n\n" + getMainMenuText();
            case "filter_none":
                session.setCurrentFilter(new NoFilter());
                session.setPendingStep(UserSession.PendingStep.NONE);
                return "✅ Выбран режим «Все новости».\n\n" + getMainMenuText();
            case "more_news":
                return getMoreNews(session);
            case "universal_back":
                return handleBack(session);
            case "explain_news":
                session.setPendingStep(UserSession.PendingStep.WAITING_AI);
                List<NewsItem> lastNews = session.getLastViewedNews();
                StringBuilder promptText = new StringBuilder("Выберите новость для объяснения:\n\n");

                if (lastNews != null && !lastNews.isEmpty()) {
                    int limit = Math.min(5, lastNews.size());
                    for (int i = 0; i < limit; i++) {
                        String title = lastNews.get(i).title();
                        if (title.length() > 40) {
                            title = title.substring(0, 37) + "...";
                        }
                        promptText.append(i + 1).append(". ").append(title).append("\n");
                    }
                } else {
                    promptText.append("Нет загруженных новостей.\n");
                }
                session.setLastAiPromptText(promptText.toString());
                return promptText.toString();
            default:
                return "Неизвестная команда.";
        }
    }

    public String handleBack(UserSession session) {
        switch (session.getPendingStep()) {
            case VIEWING_NEWS:
                session.setPendingStep(UserSession.PendingStep.WAITING_SOURCE);
                return "Выберите источник новостей:";
            case WAITING_SOURCE:
                session.setPendingStep(UserSession.PendingStep.NONE);
                return getMainMenuText();
            case WAITING_AI:
                session.setPendingStep(UserSession.PendingStep.NONE);
                return getMainMenuText();
            case WAITING_FILTER:
            case WAITING_SEARCH:
            case NONE:
            default:
                session.setPendingStep(UserSession.PendingStep.NONE);
                return getMainMenuText();
        }
    }

    public String getMainMenuText() {
        return "👋 Привет! Я бот-викторина с новостями.\n\n" +
                "Для начала выберите, какие новости вам показывать:\n" +
                "🌿 Только хорошие (без негатива)\n" +
                "🌍 Все новости подряд";
    }

    private String handleSourceChoice(String input, UserSession session) {
        String sourceId;
        switch (input) {
            case "1" -> sourceId = "source_ria";
            case "2" -> sourceId = "source_interfax";
            case "3" -> sourceId = "source_lenta";
            default -> {
                return "Пожалуйста, выберите 1, 2 или 3:\n" +
                        "1 — РИА Новости\n2 — Интерфакс\n3 — Lenta.ru";
            }
        }

        session.setCurrentSource(sourceId);
        session.setPendingStep(UserSession.PendingStep.WAITING_FILTER);
        return "Настроить фильтр негатива? (да/нет)";
    }

    private String handleFilterChoice(String input, UserSession session) {
        boolean enabled;
        if (input.equalsIgnoreCase("да") || input.equalsIgnoreCase("yes") || input.equalsIgnoreCase("y")) {
            enabled = true;
        } else if (input.equalsIgnoreCase("нет") || input.equalsIgnoreCase("no") || input.equalsIgnoreCase("n")) {
            enabled = false;
        } else {
            return "Ответьте да или нет:";
        }

        session.setCurrentFilter(enabled ? new SentimentFilter(this.sentimentAnalyzer) : new NoFilter());
        session.setPendingStep(UserSession.PendingStep.VIEWING_NEWS);

        String newsText = getNewsForSource(session.getCurrentSource(), session);
        String prefix = enabled ? "Включен фильтр негатива.\n\n" : "";
        return prefix + newsText;
    }

    public String getNewsForSource(String sourceId, UserSession session) {
        session.setCurrentSource(sourceId);

        NewsSource selectedSource = newsSourceFactory.createSourceById(sourceId);
        newsBotService.setNewsSource(selectedSource);

        List<NewsItem> newsList = newsBotService.getLatestNews();

        NewsFilter filter = session.getCurrentFilter();
        if (filter != null) {
            newsList = filter.filter(newsList);
        }
        session.setCurrentNewsFeed(newsList);
        session.setLastViewedNews(newsList);
        session.setCurrentNewsOffset(0);
        luceneSearchService.indexNews(newsList);
        return newsBotService.formatNewsForTelegram(newsList);
    }

    public String getMoreNews(UserSession session) {
        List<NewsItem> feed = session.getCurrentNewsFeed();
        int offset = session.getCurrentNewsOffset();

        List<NewsItem> nextPage = newsBotService.getNextPage(feed, offset, 5);

        if (nextPage.isEmpty()) {
            return "Больше новостей нет.";
        }

        session.setCurrentNewsOffset(offset + 5);

        return newsBotService.formatNewsForTelegram(nextPage);
    }

    public List<NewsItem> getDigestNews(UserSession session){
        VkNewsSource vkSource = new VkNewsSource();
        List<NewsItem> vkNews = vkSource.fetch();
        return digestService.getTop4News(vkNews);
    }

    public String startDialog(UserSession session) {
        session.setStarted(true);
        String greeting = "Привет! Я бот-викторина. Напиши \\help, чтобы узнать правила.\n\n";
        return greeting + askNextQuestion(session);
    }

    public String processAnswer(String userAnswer, UserSession session) {
        Question currentQuestion = session.getCurrentQuestion();
        if (!session.isStarted() || currentQuestion == null) {
            return "Пожалуйста, напиши /start или /help, чтобы начать.";
        }

        String trimmedAnswer = userAnswer.trim();

        if (HELP_COMMAND.equals(trimmedAnswer)) {
            return getHelpText() + "\n" + askNextQuestion(session);
        }

        session.incrementTotalCount();
        String resultMessage;

        if (answerChecker.isCorrect(trimmedAnswer, currentQuestion)) {
            session.incrementCorrectCount();
            resultMessage = "Верно!\n";
        } else {
            resultMessage = "Неверно. Правильный ответ: " + askNextQuestion(session);
        }

        resultMessage += "Счёт: " + session.getCorrectCount() + " из " + session.getTotalCount() + "\n\n";
        return resultMessage + askNextQuestion(session);
    }

    private String askNextQuestion(UserSession session) {
        Question nextQuestion = questionProvider.nextQuestion();
        session.setCurrentQuestion(nextQuestion);
        if (nextQuestion == null) {
            return "Викторина окончена!";
        }
        return nextQuestion.getText();
    }

    public String getHelpText() {
        return "Правила простые: я задаю вопрос, ты пишешь ответ. " +
                "В любой момент напиши \\help, чтобы увидеть это сообщение.";
    }

    public String searchNews(String keyword, UserSession session){
        List<NewsItem> feed = session.getCurrentNewsFeed();
        if (feed == null || feed.isEmpty()){
            getNewsForSource(session.getCurrentSource(), session);
            feed = session.getCurrentNewsFeed();
        }
        List<NewsItem> foundNews = luceneSearchService.search(keyword);
        session.setLastViewedNews(foundNews);
        if (foundNews.isEmpty()){
            return "По запросу «" + keyword + "» ничего не найдено.";
        }
        return "🔍 Результаты поиска по запросу «" + keyword + "»:\n\n"
                + newsBotService.formatNewsForTelegram(foundNews);
    }
}