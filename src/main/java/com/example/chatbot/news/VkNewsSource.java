package com.example.chatbot.news;

import com.example.chatbot.model.NewsItem;
import com.vk.api.sdk.client.TransportClient;
import com.vk.api.sdk.client.VkApiClient;
import com.vk.api.sdk.client.actors.ServiceActor;
import com.vk.api.sdk.httpclient.HttpTransportClient;
import com.vk.api.sdk.objects.photos.PhotoSizes;
import com.vk.api.sdk.objects.wall.WallItem;
import com.vk.api.sdk.objects.wall.WallpostAttachment;
import com.vk.api.sdk.objects.wall.responses.GetResponse;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class VkNewsSource implements NewsSource {
    private static final String SERVICE_TOKEN = System.getenv("VK_SERVICE_TOKEN");
    private static final int APP_ID = Integer.parseInt(System.getenv("VK_APP_ID"));
    private static final long RIA_GROUP_ID = -15755094L;

    private static final int MAX_TITLE_LENGTH = 250;
    private static final int MAX_TEXT_LENGTH = 220;
    private static final int MIN_SPACE_SEARCH_LENGTH = 100;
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
                String cleanText = text.replaceAll("https?://\\S+", "").trim();
                int endOfLine = cleanText.indexOf('\n');
                int endOfSentence = cleanText.indexOf(". ");

                int cutIndex = -1;
                if (endOfLine > 0 && endOfSentence > 0) {
                    cutIndex = Math.min(endOfLine, endOfSentence);
                } else if (endOfLine > 0) {
                    cutIndex = endOfLine;
                } else if (endOfSentence > 0) {
                    cutIndex = endOfSentence;
                }

                String title;
                if (cutIndex > 0 && cutIndex <= MAX_TITLE_LENGTH) {
                    title = cleanText.substring(0, cutIndex).trim();
                } else if (cleanText.length() > MAX_TEXT_LENGTH) {
                    int lastSpace = cleanText.lastIndexOf(' ', MAX_TEXT_LENGTH);
                    title = (lastSpace > MIN_SPACE_SEARCH_LENGTH ? cleanText.substring(0, lastSpace) : cleanText.substring(0, MAX_TEXT_LENGTH)) + "...";
                } else {
                    title = cleanText;
                }

                String imageUrl = null;
                if (post.getAttachments() != null) {
                    for (WallpostAttachment attachment : post.getAttachments()) {
                        if (attachment.getPhoto() != null && attachment.getPhoto().getSizes() != null) {
                            List<PhotoSizes> sizes = attachment.getPhoto().getSizes();
                            if (!sizes.isEmpty()) {
                                imageUrl = sizes.get(sizes.size() - 1).getUrl().toString();
                                break;
                            }
                        }
                    }
                }

                result.add(new NewsItem(
                        title,
                        text,
                        SOURCE_NAME,
                        "https://vk.com" + "/wall" + RIA_GROUP_ID + "_" + post.getId(),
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