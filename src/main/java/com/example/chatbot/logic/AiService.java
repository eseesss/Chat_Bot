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

            // Проверяем на стандартную заглушку модерации
            if (answer.contains("Разговоры на некоторые темы") ||
                    answer.contains("не обладает собственным мнением") ||
                    answer.contains("временно ограничены")) {

                return "🤖 К сожалению, я не могу анализировать эту новость.\n\n" +
                        "Нейросети (включая GigaChat) имеют встроенные ограничения безопасности и не обсуждают политические и чувствительные темы.\n\n" +
                        "Но вы можете выбрать новость на другую тему (спорт, наука, технологии), и я с радостью её объясню!";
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

        StringBuilder context = new StringBuilder();
        context.append("Ниже приведен список новостей:\n\n");

        for (int i = 0; i < newsList.size(); i++) {
            context.append("--- НОВОСТЬ №").append(i + 1).append(" ---\n");
            context.append(newsList.get(i).title()).append("\n");
            context.append(newsList.get(i).text()).append("\n\n");
        }

        String finalPrompt = context.toString() +
                "\n\nТы — преподаватель. Составь ОЧЕНЬ КРАТКИЙ конспект (максимум 800 символов).\n" +
                "ПРАВИЛА:\n" +
                "1. Только самое главное (суть и 2-3 факта).\n" +
                "2. Без ссылок на источники и лишних деталей.\n" +
                "3. Используй маркированный список.\n" +
                "4. Уложись строго в 800 символов.\n" +
                "Если пользователь указал номер новости, составь конспект ТОЛЬКО по этой новости.\n\n" +
                "Запрос пользователя: " + userPrompt;

        return askAi(finalPrompt);
    }
}