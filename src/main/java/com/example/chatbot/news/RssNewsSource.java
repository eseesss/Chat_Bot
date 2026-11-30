package com.example.chatbot.news;

import com.example.chatbot.model.NewsItem;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import com.rometools.rome.feed.synd.SyndContent;
import java.util.Optional;

import java.net.URL;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class RssNewsSource implements NewsSource {

    private final String url;
    private final String name;

    public RssNewsSource(String url, String name) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("URL не может быть пустым");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Имя источника не может быть пустым");
        }
        this.url = url;
        this.name = name;
    }

    @Override
    public List<NewsItem> fetch() {
        List<NewsItem> result = new ArrayList<>();
        try {
            URL feedUrl = new URL(url);
            SyndFeedInput input = new SyndFeedInput();
            SyndFeed feed = input.build(new XmlReader(feedUrl));

            for (SyndEntry entry : feed.getEntries()) {
                String title = entry.getTitle();
                String text = Optional.ofNullable(entry.getDescription())
                        .map(SyndContent::getValue)
                        .orElse("");
                String link = entry.getLink();
                LocalDateTime published = Optional.ofNullable(entry.getPublishedDate())
                        .map(date -> date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime())
                        .orElse(LocalDateTime.now());

                String imageUrl = null;
                if (entry.getEnclosures() != null && !entry.getEnclosures().isEmpty()) {
                    imageUrl = entry.getEnclosures().get(0).getUrl();
                }
                if (imageUrl == null || imageUrl.isEmpty()) {
                    java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("<img[^>]+src=\"([^\"]+)\"");
                    java.util.regex.Matcher matcher = pattern.matcher(text);
                    if (matcher.find()) {
                        imageUrl = matcher.group(1);
                    }
                }
                if (imageUrl == null || imageUrl.isEmpty()) {
                    imageUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ac/No_image_available.svg/600px-No_image_available.svg.png";
                }

                result.add(new NewsItem(title, text, name, link, published, imageUrl, 0));
            }
        } catch (Exception e) {
            System.err.println("Ошибка при чтении RSS " + url + ": " + e.getMessage());
        }
        return result;
    }

    @Override
    public String getName() {
        return name;
    }
}