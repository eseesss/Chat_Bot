package com.example.chatbot.logic;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StabilityImageService {

    private final HttpClient httpClient;
    private final Set<String> usedUrls = new HashSet<>();

    public StabilityImageService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public byte[] generateImage(String newsTitle) throws Exception {
        String searchQuery = extractSearchQuery(newsTitle);
        System.out.println("Ищем фото для новости [" + newsTitle + "] по запросу: " + searchQuery);

        // 1. Ищем реальную фотографию через Bing Images по ключевой фразе
        String imageUrl = findImageViaWebSearch(searchQuery);

        if (imageUrl != null) {
            usedUrls.add(imageUrl);
            try {
                return downloadBytes(imageUrl);
            } catch (Exception e) {
                System.err.println("Не удалось скачать найденное фото (" + e.getMessage() + "), создаём карточку...");
            }
        }

        // 2. Резерв: стильная новостная карточка средствами Java, если сайт не отдал картинку
        return createNewsCardImage(newsTitle, searchQuery);
    }

    private String extractSearchQuery(String text) {
        String lower = text.toLowerCase();

        if (lower.contains("медал") || lower.contains("золот") || lower.contains("чемпион") || lower.contains("турнир") || lower.contains("пловец") || lower.contains("плаван")) {
            return "золотая медаль плавание спорт";
        }
        if (lower.contains("футбол") || lower.contains("матч") || lower.contains("хокке") || lower.contains("фанат") || lower.contains("стадион")) {
            return "футбольный стадион матч";
        }
        if (lower.contains("полиц") || lower.contains("задержан") || lower.contains("суд") || lower.contains("закон") || lower.contains("протест")) {
            return "полиция патруль город";
        }
        if (lower.contains("цвет") || lower.contains("памятник") || lower.contains("могил") || lower.contains("мемориал") || lower.contains("праздник") || lower.contains("москв")) {
            return "Москва Кремль Могила Неизвестного Солдата";
        }
        if (lower.contains("космос") || lower.contains("ракет") || lower.contains("спутник") || lower.contains("мкс") || lower.contains("лун")) {
            return "запуск ракеты космос";
        }
        if (lower.contains("рубл") || lower.contains("доллар") || lower.contains("банк") || lower.contains("эконом") || lower.contains("нефт") || lower.contains("газ")) {
            return "финансы биржа экономика";
        }
        if (lower.contains("погод") || lower.contains("снег") || lower.contains("дожд") || lower.contains("мороз") || lower.contains("ураган")) {
            return "погода шторм город";
        }
        if (lower.contains("самолет") || lower.contains("авиа") || lower.contains("поезд") || lower.contains("дорог") || lower.contains("транспорт")) {
            return "самолет аэропорт";
        }
        if (lower.contains("врач") || lower.contains("больниц") || lower.contains("медицин") || lower.contains("вирус") || lower.contains("здоров")) {
            return "медицина больница врачи";
        }
        if (lower.contains("ии") || lower.contains("нейросет") || lower.contains("технолог") || lower.contains("робот") || lower.contains("учен")) {
            return "технологии наука лаборатория";
        }

        return text.replaceAll("https?://\\S+", "")
                .replaceAll("[^а-яА-Яa-zA-Z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String findImageViaWebSearch(String query) {
        try {
            String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String searchUrl = "https://" + "https://bing.com" + "/images/search?q=" + encoded + "&first=1";

            Document doc = Jsoup.connect(searchUrl)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8")
                    .timeout(10000)
                    .get();

            Elements cards = doc.select("a.iusc");
            Pattern urlPattern = Pattern.compile("\"murl\"\\s*:\\s*\"(https?:\\\\?/\\\\?/[^\"]+)\"");

            for (Element card : cards) {
                String mAttr = card.attr("m");
                Matcher matcher = urlPattern.matcher(mAttr);
                if (matcher.find()) {
                    String imgUrl = matcher.group(1).replace("\\/", "/");
                    String lower = imgUrl.toLowerCase();
                    if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png"))
                            && !usedUrls.contains(imgUrl)) {
                        System.out.println("Найдено фото в Bing: " + imgUrl);
                        return imgUrl;
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Веб-поиск фото недоступен: " + e.getMessage());
        }
        return null;
    }

    private byte[] downloadBytes(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Код ответа: " + response.statusCode());
        }
        return response.body();
    }

    private byte[] createNewsCardImage(String title, String category) throws Exception {
        int width = 800;
        int height = 500;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        GradientPaint gradient = new GradientPaint(0, 0, new Color(25, 42, 86), width, height, new Color(39, 60, 117));
        g.setPaint(gradient);
        g.fillRect(0, 0, width, height);

        g.setColor(new Color(232, 65, 24));
        g.fillRect(0, 0, width, 14);

        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.setColor(new Color(251, 197, 49));
        g.drawString("БУМ НЕДЕЛИ • " + category.toUpperCase(), 50, 75);

        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        String cleanTitle = title.replaceAll("[^а-яА-Яa-zA-Z0-9\\s.,!?-]", "").trim();
        String[] words = cleanTitle.split("\\s+");
        StringBuilder line = new StringBuilder();
        int y = 150;
        for (String word : words) {
            if (g.getFontMetrics().stringWidth(line + " " + word) > width - 100) {
                g.drawString(line.toString(), 50, y);
                y += 46;
                line = new StringBuilder(word);
                if (y > 400) break;
            } else {
                if (!line.isEmpty()) line.append(" ");
                line.append(word);
            }
        }
        if (!line.isEmpty() && y <= 400) {
            g.drawString(line.toString(), 50, y);
        }

        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baos);
        return baos.toByteArray();
    }
}
