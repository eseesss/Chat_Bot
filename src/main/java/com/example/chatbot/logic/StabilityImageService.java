package com.example.chatbot.logic;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class StabilityImageService {

    private record CardTheme(String categoryName, Color bgStart, Color bgEnd, Color accentColor) {}

    public byte[] generateImage(String newsTitle) throws Exception {
        CardTheme theme = detectTheme(newsTitle);
        return createStyledNewsCard(newsTitle, theme);
    }

    private CardTheme detectTheme(String text) {
        String lower = text.toLowerCase();

        if (lower.contains("медал") || lower.contains("золот") || lower.contains("чемпион") || lower.contains("турнир") || lower.contains("пловец") || lower.contains("футбол") || lower.contains("хокке") || lower.contains("матч")) {
            return new CardTheme("СПОРТ И ПОБЕДЫ", new Color(13, 59, 62), new Color(22, 105, 102), new Color(255, 195, 0));
        }
        if (lower.contains("космос") || lower.contains("ракет") || lower.contains("спутник") || lower.contains("мкс") || lower.contains("лун") || lower.contains("учен") || lower.contains("технолог")) {
            return new CardTheme("НАУКА И КОСМОС", new Color(28, 22, 66), new Color(64, 43, 128), new Color(0, 210, 255));
        }
        if (lower.contains("рубл") || lower.contains("доллар") || lower.contains("банк") || lower.contains("эконом") || lower.contains("нефт") || lower.contains("газ")) {
            return new CardTheme("ЭКОНОМИКА", new Color(24, 34, 48), new Color(44, 62, 80), new Color(46, 204, 113));
        }
        if (lower.contains("полиц") || lower.contains("задержан") || lower.contains("суд") || lower.contains("закон") || lower.contains("протест") || lower.contains("чп")) {
            return new CardTheme("ПРОИСШЕСТВИЯ", new Color(58, 20, 32), new Color(98, 32, 48), new Color(255, 94, 87));
        }
        if (lower.contains("москв") || lower.contains("цвет") || lower.contains("памятник") || lower.contains("праздник") || lower.contains("город")) {
            return new CardTheme("В СТРАНЕ", new Color(20, 38, 76), new Color(36, 72, 138), new Color(255, 177, 66));
        }

        return new CardTheme("ГЛАВНОЕ ЗА НЕДЕЛЮ", new Color(25, 32, 56), new Color(45, 58, 96), new Color(255, 107, 107));
    }

    private byte[] createStyledNewsCard(String title, CardTheme theme) throws Exception {
        int width = 900;
        int height = 540;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // 1. Фоновый диагональный градиент
        GradientPaint gradient = new GradientPaint(0, 0, theme.bgStart(), width, height, theme.bgEnd());
        g.setPaint(gradient);
        g.fillRect(0, 0, width, height);

        // 2. Декоративные полупрозрачные круги на фоне
        g.setColor(new Color(255, 255, 255, 14));
        g.fillOval(width - 340, -120, 480, 480);
        g.setColor(new Color(255, 255, 255, 9));
        g.fillOval(width - 220, 140, 360, 360);

        // 3. Скруглённый бейдж рубрики сверху слева
        String badgeText = "🔥 БУМ НЕДЕЛИ  •  " + theme.categoryName();
        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        FontMetrics badgeFm = g.getFontMetrics();
        int badgeWidth = badgeFm.stringWidth(badgeText) + 36;
        int badgeHeight = 38;

        g.setColor(new Color(theme.accentColor().getRed(), theme.accentColor().getGreen(), theme.accentColor().getBlue(), 45));
        g.fill(new RoundRectangle2D.Double(55, 45, badgeWidth, badgeHeight, 18, 18));

        g.setColor(theme.accentColor());
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Double(55, 45, badgeWidth, badgeHeight, 18, 18));
        g.drawString(badgeText, 73, 70);

        // <--- ИЗМЕНЕНО: увеличили допустимую длину заголовка до 230 символов, чтобы первое предложение до точки помещалось целиком
        String cleanTitle = title
                .replaceAll("https?://\\S+", "")
                .replaceAll("[^а-яА-Яa-zA-Z0-9\\s.,!?«»\"-]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        if (cleanTitle.length() > 230) {
            int lastSpace = cleanTitle.lastIndexOf(' ', 230);
            cleanTitle = (lastSpace > 120 ? cleanTitle.substring(0, lastSpace) : cleanTitle.substring(0, 230)) + "...";
        }

        // <--- ИЗМЕНЕНО: увеличили высоту вертикальной акцентной полосы под более длинный заголовок
        int textStartY = 140;
        g.setColor(theme.accentColor());
        g.fillRoundRect(55, textStartY - 24, 6, 265, 6, 6);

        // <--- ИЗМЕНЕНО: размер шрифта 29 и шаг строк 42, чтобы длинное предложение до точки влезло в 6 строк
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 29));
        String[] words = cleanTitle.split("\\s+");
        StringBuilder line = new StringBuilder();
        int y = textStartY;
        int maxTextWidth = width - 140;

        for (String word : words) {
            if (g.getFontMetrics().stringWidth(line + " " + word) > maxTextWidth) {
                g.drawString(line.toString(), 82, y);
                y += 42;
                line = new StringBuilder(word);
                if (y > 410) break;
            } else {
                if (!line.isEmpty()) line.append(" ");
                line.append(word);
            }
        }
        if (!line.isEmpty() && y <= 410) {
            g.drawString(line.toString(), 82, y);
        }

        // 7. Нижняя разделительная линия и подпись источника
        g.setColor(new Color(255, 255, 255, 35));
        g.fillRect(55, 445, width - 110, 1);

        String currentDate = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy", new Locale("ru")));
        g.setFont(new Font("SansSerif", Font.PLAIN, 18));
        g.setColor(new Color(210, 220, 240));
        g.drawString("РИА Новости  •  Дайджест от " + currentDate, 55, 485);

        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baos);
        return baos.toByteArray();
    }
}
