package com.example.chatbot.logic;

import chat.giga.client.GigaChatClient;
import chat.giga.client.auth.AuthClient;
import chat.giga.client.auth.AuthClientBuilder;
import chat.giga.model.ModelName;
import chat.giga.model.Scope;
import chat.giga.model.completion.ChatMessage;
import chat.giga.model.completion.ChatMessageRole;
import chat.giga.model.completion.CompletionRequest;
import chat.giga.model.completion.CompletionResponse;
import com.example.chatbot.model.NewsItem;

import java.util.List;

public class AiService {
    private final GigaChatClient client;

    public AiService() {
        String authKey = System.getenv("GIGACHAT_AUTH_KEY");
        if (authKey == null || authKey.isEmpty()) {
            throw new IllegalStateException("Не задан GIGACHAT_AUTH_KEY в переменных окружения!");
        }
        this.client = GigaChatClient.builder()
                .verifySslCerts(false)
                .authClient(AuthClient.builder()
                        .withOAuth(AuthClientBuilder.OAuthBuilder.builder()
                                .scope(Scope.GIGACHAT_API_PERS)
                                .authKey(authKey)
                                .build())
                        .build())
                .build();
    }

    public String askAi(String userPrompt) {
        try {
            CompletionResponse response = client.completions(CompletionRequest.builder()
                    .model(ModelName.GIGA_CHAT_PRO_2)
                    .message(ChatMessage.builder()
                            .role(ChatMessageRole.USER)
                            .content(userPrompt)
                            .build())
                    .build());

            String answer = response.choices().getFirst().message().content();

            if (answer.contains("Разговоры на некоторые темы") ||
                    answer.contains("не обладает собственным мнением") ||
                    answer.contains("временно ограничены")) {

                return "🤖 К сожалению, я не могу обработать этот текст.\n\n" +
                        "Нейросети (включая GigaChat) имеют встроенные ограничения безопасности.\n\n" +
                        "Попробуйте выбрать другую новость (спорт, наука, технологии).";
            }

            return answer;

        } catch (Exception e) {
            System.err.println("Ошибка при обращении к GigaChat: " + e.getMessage());
            return "Ошибка при обращении к нейросети: " + e.getMessage();
        }
    }

    public String explainNews(String userPrompt, List<NewsItem> newsList) {
        if (newsList == null || newsList.isEmpty()) {
            return askAi(userPrompt);
        }

        try {
            int newsNumber = Integer.parseInt(userPrompt.trim()) - 1;
            if (newsNumber >= 0 && newsNumber < newsList.size()) {
                NewsItem selected = newsList.get(newsNumber);
                String safeTitle = cleanTextForAi(selected.title());

                String prompt = "Перепиши следующий текст в виде 3-4 кратких тезисов. Не давай оценок, только факты:\n\n" + safeTitle;
                return askAi(prompt);
            }
        } catch (NumberFormatException e) {
        }

        StringBuilder context = new StringBuilder();
        context.append("Ниже приведен список заголовков. Перепиши каждый в виде краткого факта (1-2 предложения):\n\n");
        for (int i = 0; i < newsList.size(); i++) {
            String safeTitle = cleanTextForAi(newsList.get(i).title());
            context.append(i + 1).append(". ").append(safeTitle).append("\n");
        }

        String finalPrompt = context.toString() + "\nЗапрос: " + userPrompt;
        return askAi(finalPrompt);
    }

    private String cleanTextForAi(String text) {
        if (text == null) return "";
        String clean = text;
        // Заменяем политические термины на нейтральные
        clean = clean.replaceAll("(?i)дептранс", "транспортная служба");
        clean = clean.replaceAll("(?i)ведомство", "организация");
        clean = clean.replaceAll("(?i)департамент", "служба");
        clean = clean.replaceAll("(?i)министерство", "организация");
        clean = clean.replaceAll("(?i)правительство", "руководство");
        clean = clean.replaceAll("(?i)мэрия", "городская администрация");
        clean = clean.replaceAll("(?i)путин", "президент");
        clean = clean.replaceAll("(?i)кремль", "резиденция");
        clean = clean.replaceAll("(?i)госдума", "парламент");
        clean = clean.replaceAll("(?i)сво", "спецоперация");
        clean = clean.replaceAll("(?i)украина", "соседняя страна");
        clean = clean.replaceAll("(?i)москва", "столица");
        return clean;
    }
}