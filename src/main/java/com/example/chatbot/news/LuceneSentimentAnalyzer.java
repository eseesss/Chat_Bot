package com.example.chatbot.news;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.ru.RussianAnalyzer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;

import java.io.IOException;
import java.io.StringReader;
import java.util.Set;

public class LuceneSentimentAnalyzer implements SentimentAnalyzer {
    private final Analyzer analyzer = new RussianAnalyzer();
    private final Set<String> negativeStems;

    public LuceneSentimentAnalyzer(Set<String> negativeStems) {
        this.negativeStems = negativeStems;
    }

    @Override
    public boolean isNegative(String text) {
        if (text == null || text.isBlank()) return false;

        try (TokenStream ts = analyzer.tokenStream("text", new StringReader(text))) {
            CharTermAttribute term = ts.addAttribute(CharTermAttribute.class);
            ts.reset();
            while (ts.incrementToken()) {
                String lemma = term.toString();

                if (negativeStems.contains(lemma)) {
                    return true;
                }
            }
            ts.end();
        } catch (IOException e) {
            System.err.println("Ошибка при анализе текста: " + e.getMessage());
        }
        return false;
    }
}