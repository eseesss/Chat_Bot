package com.example.chatbot.logic;

import com.example.chatbot.model.NewsItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DigestService {
    public List<NewsItem> getTop4News(List<NewsItem> newsFeed) {

        if (newsFeed == null || newsFeed.isEmpty()) {
            return new ArrayList<>();
        }

        List<NewsItem> sortedNews = new ArrayList<>(newsFeed);
        sortedNews.sort(new Comparator<NewsItem>() {
            @Override
            public int compare(NewsItem news1, NewsItem news2) {
                return Integer.compare(news2.popularity(), news1.popularity());
            }
        }
        );

        int limit = Math.min(4, sortedNews.size());
        return new ArrayList<>(sortedNews.subList(0, limit));
    }
}
