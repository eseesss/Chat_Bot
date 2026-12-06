package com.example.chatbot.news;


import com.example.chatbot.model.NewsItem;
import java.util.List;
import java.util.stream.Collectors;
public class SentimentFilter implements NewsFilter{

    private final SentimentAnalyzer analyzer;
    public SentimentFilter(SentimentAnalyzer analyzer) {
        this.analyzer = analyzer;
    }



    @Override
    public List<NewsItem> filter(List<NewsItem> newsList) {
        if (newsList == null || newsList.isEmpty()) {
            return List.of();
        }
        return newsList.stream()
                .filter(item -> !analyzer.isNegative(item.title() + " " + item.text()))
                .collect(Collectors.toList());
    }


}
