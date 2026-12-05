package com.example.chatbot.news;

import com.example.chatbot.model.NewsItem;
import com.vk.api.sdk.client.TransportClient;
import com.vk.api.sdk.client.VkApiClient;
import com.vk.api.sdk.client.actors.ServiceActor;
import com.vk.api.sdk.httpclient.HttpTransportClient;
import com.vk.api.sdk.objects.wall.WallItem;
import com.vk.api.sdk.objects.wall.responses.GetResponse;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class VkNewsSource implements NewsSource {
    private static final String SERVICE_TOKEN = System.getenv("VK_SERVICE_TOKEN");
    private static final int APP_ID = Integer.parseInt(System.getenv("VK_APP_ID"));
    private static final long RIA_GROUP_ID = -15755094L;

    // Имя источника теперь константа класса
    private static final String SOURCE_NAME = "РИА Новости (ВК)";

    private static final TransportClient transportClient = new HttpTransportClient();
    private static final VkApiClient vk = new VkApiClient(transportClient);
    private static final ServiceActor actor = new ServiceActor(APP_ID, SERVICE_TOKEN);

    // Конструктор пустой, так как все данные уже внутри
    public VkNewsSource() {
    }

    @Override
    public List<NewsItem> fetch() {
        List<NewsItem> result = new ArrayList<>();
        try {
            GetResponse response = vk.wall().get(actor)
                    .ownerId(RIA_GROUP_ID)
                    .count(50)
                    .execute();

            for (WallItem post : response.getItems()) {
                int popularity = calculatePopularityScore(post);
                String text = post.getText() != null ? post.getText() : "";
                String title = text.length() > 50 ? text.substring(0, 50) + "..." : text;

                String imageUrl = null;

                java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(https?://ria\\.ru/\\S+)");
                java.util.regex.Matcher matcher = pattern.matcher(text);
                String articleUrl = null;
                if (matcher.find()) {
                    articleUrl = matcher.group(1);
                    articleUrl = articleUrl.replaceAll("[.,;!?]+$", "");
                }

                if (articleUrl != null) {
                    try {
                        org.jsoup.nodes.Document doc = org.jsoup.Jsoup.connect(articleUrl)
                                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                                .timeout(5000)
                                .get();


                        org.jsoup.nodes.Element imgElement = doc.selectFirst("img[itemprop=associatedMedia]");
                        if (imgElement == null) {
                            imgElement = doc.selectFirst(".article__image img");
                        }

                        if (imgElement != null) {
                            imageUrl = imgElement.absUrl("src");
                        }
                    } catch (Exception e) {
                        System.err.println("Не удалось спарсить картинку с " + articleUrl + ": " + e.getMessage());
                    }
                }

                if (imageUrl == null || imageUrl.isEmpty()) {
                    imageUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ac/No_image_available.svg/600px-No_image_available.svg.png";
                }
                result.add(new NewsItem(
                        title,
                        text,
                        SOURCE_NAME,
                        "https://vk.com/wall" + RIA_GROUP_ID + "_" + post.getId(),
                        LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond(post.getDate()), ZoneId.systemDefault()),
                        imageUrl,
                        popularity
                ));
            }
        } catch (Exception e) {
            System.err.println("Ошибка при чтении ВК " + SOURCE_NAME + ": " + e.getMessage());
        }
        return result;
    }

    private int calculatePopularityScore(WallItem post) {
        int likes = post.getLikes() != null ? post.getLikes().getCount() : 0;
        int comments = post.getComments() != null ? post.getComments().getCount() : 0;
        int reposts = post.getReposts() != null ? post.getReposts().getCount() : 0;
        int views = post.getViews() != null ? post.getViews().getCount() : 1;

        double rawPopularity = (double) (likes + comments + reposts) / Math.max(views, 1) * 100;
        return (int) Math.round(rawPopularity);
    }

    @Override
    public String getName() {
        return SOURCE_NAME;
    }
}