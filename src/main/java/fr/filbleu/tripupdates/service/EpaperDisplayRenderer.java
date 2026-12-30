package fr.filbleu.tripupdates.service;

import fr.filbleu.tripupdates.api.dto.DeviceInfosResult;
import fr.filbleu.tripupdates.api.dto.DownstreamStopArrivalResult;
import fr.filbleu.tripupdates.api.dto.LineStatusResult;
import fr.filbleu.tripupdates.api.dto.UpcomingTripResult;
import fr.filbleu.tripupdates.api.dto.WeatherForecastResult;
import fr.filbleu.tripupdates.api.dto.WeatherForecastResult.PeriodForecast;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Service
public class EpaperDisplayRenderer implements DisplayInterface {

    public static final int WIDTH = 400;
    public static final int HEIGHT = 300;

    private static final int MARGIN = 12;
    private static final int CONTENT_WIDTH = WIDTH - 2 * MARGIN;
    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Europe/Paris");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE dd MMMM uuuu", Locale.FRENCH);
    private static final Font NORMAL = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private static final Font SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 10);
    private static final Font BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    private static final Font ARRIVAL_TIME = new Font(Font.SANS_SERIF, Font.BOLD, 20);

    @Override
    public String id() {
        return DisplayInterface.DEFAULT_ID;
    }

    @Override
    public String name() {
        return "Standard";
    }

    @Override
    public MediaType contentType() {
        return MediaType.IMAGE_PNG;
    }

    @Override
    public byte[] render(DeviceInfosResult infos) throws IOException {
        return render(infos, false, null);
    }

    public byte[] renderStandardV2(DeviceInfosResult infos) throws IOException {
        return render(infos, true, null);
    }

    public byte[] renderEmel(DeviceInfosResult infos, String noAlertMessage) throws IOException {
        return render(infos, true, noAlertMessage);
    }

    private byte[] render(DeviceInfosResult infos, boolean largeTypography, String noAlertMessage)
            throws IOException {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_BYTE_BINARY);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            drawHeader(graphics, infos, largeTypography);
            drawAlertPanel(graphics, infos.lineStatus(), largeTypography, noAlertMessage);
            drawTrips(graphics, infos.trips(), 94, largeTypography);
            drawWeather(graphics, infos.weather(), 220);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", output)) {
            throw new IOException("No PNG image writer is available");
        }
        return output.toByteArray();
    }

    private void drawHeader(Graphics2D graphics, DeviceInfosResult infos, boolean largeTypography) {
        graphics.setColor(Color.BLACK);
        graphics.fillRect(0, 0, WIDTH, largeTypography ? 39 : 31);
        graphics.setColor(Color.WHITE);
        graphics.setFont(largeTypography ? BOLD.deriveFont(26f) : BOLD);
        graphics.drawString(
                LocalTime.now(DISPLAY_ZONE).format(TIME_FORMAT),
                largeTypography ? 2 : MARGIN,
                largeTypography ? 30 : 20);
        String date = LocalDate.now(DISPLAY_ZONE).format(DATE_FORMAT).toUpperCase(Locale.FRENCH);
        graphics.setFont(largeTypography ? BOLD.deriveFont(9f) : BOLD);
        FontMetrics dateMetrics = graphics.getFontMetrics();
        int dateX = (WIDTH - dateMetrics.stringWidth(date)) / 2;
        int headerBaseline = largeTypography ? 25 : 20;
        graphics.drawString(date, dateX, headerBaseline);
        String commune = safe(infos.weather().commune());
        graphics.setFont(BOLD);
        FontMetrics communeMetrics = graphics.getFontMetrics();
        int communeWidth = Math.max(0, WIDTH - MARGIN - (dateX + dateMetrics.stringWidth(date)) - MARGIN);
        drawFitted(
                graphics,
                commune,
                WIDTH - MARGIN - Math.min(communeMetrics.stringWidth(commune), communeWidth),
                headerBaseline,
                communeWidth);

        graphics.setColor(Color.BLACK);
        graphics.setFont(NORMAL);
        drawFitted(graphics,
                "Ligne " + safe(infos.device().line()) + "  >  " + safe(infos.device().direction()),
                MARGIN,
                largeTypography ? 50 : 46,
                222);
        graphics.setFont(BOLD);
        drawFitted(graphics, stopName(infos), MARGIN, largeTypography ? 66 : 62, CONTENT_WIDTH);
        int separatorY = largeTypography ? 72 : 68;
        graphics.drawLine(MARGIN, separatorY, WIDTH - MARGIN, separatorY);
    }

    private String stopName(DeviceInfosResult infos) {
        return infos.trips().stream()
                .map(UpcomingTripResult::stopName)
                .filter(name -> name != null && !name.isBlank())
                .findFirst()
                .orElse(safe(infos.device().stopId()));
    }

    private void drawAlertPanel(
            Graphics2D graphics, LineStatusResult status, boolean largeTypography, String noAlertMessage) {
        int x = 249;
        int y = largeTypography ? 39 : 35;
        int width = WIDTH - MARGIN - x;
        int height = largeTypography ? 33 : 24;
        List<LineStatusResult.Alert> alerts = status.alerts();
        graphics.setColor(Color.BLACK);
        if (alerts != null && !alerts.isEmpty()) {
            graphics.setFont(SMALL.deriveFont(Font.BOLD, 9f));
            String label = alerts.size() == 1 ? "ALERTE" : "ALERTE (" + alerts.size() + ")";
            FontMetrics labelMetrics = graphics.getFontMetrics();
            graphics.setFont(SMALL);
            String alertText = firstNonBlank(
                    alerts.get(0).header(),
                    alerts.get(0).description(),
                    alerts.get(0).effect(),
                    "Perturbation en cours");
            FontMetrics textMetrics = graphics.getFontMetrics();
            int lineGap = largeTypography ? 4 : 2;
            int blockHeight = labelMetrics.getAscent()
                    + labelMetrics.getDescent()
                    + lineGap
                    + textMetrics.getAscent()
                    + textMetrics.getDescent();
            int labelBaseline = y + (height - blockHeight) / 2 + labelMetrics.getAscent();
            graphics.setFont(SMALL.deriveFont(Font.BOLD, 9f));
            graphics.drawString(label, x + 4, labelBaseline);
            graphics.setFont(SMALL);
            int textBaseline = labelBaseline
                    + labelMetrics.getDescent()
                    + lineGap
                    + textMetrics.getAscent();
            drawFitted(graphics, alertText, x + 4, textBaseline, width - 8);
        } else {
            String message = status.alertFeedAvailable()
                    ? noAlertMessage == null ? "Aucune alerte publiee" : noAlertMessage
                    : "Flux d'alertes indisponible";
            if (largeTypography) {
                graphics.setFont(SMALL.deriveFont(9f));
                drawWrappedCentered(graphics, message, x + 4, y, height, width - 8, 9, 2);
            } else {
                graphics.setFont(SMALL);
                drawFitted(graphics, message, x + 4, centeredTextBaseline(graphics, y, height), width - 8);
            }
        }
    }

    private void drawTrips(
            Graphics2D graphics, List<UpcomingTripResult> trips, int titleY, boolean largeTypography) {
        graphics.setColor(Color.BLACK);
        graphics.setFont(BOLD.deriveFont(15f));
        graphics.drawString("PROCHAINS PASSAGES", MARGIN, titleY);
        drawStatePanel(graphics, trips, titleY - 20);
        graphics.setFont(NORMAL);

        if (trips == null || trips.isEmpty()) {
            graphics.drawString("Aucun passage disponible", MARGIN, titleY + 18);
        } else {
            int rowTop = titleY + 7;
            for (int index = 0; index < Math.min(2, trips.size()); index++) {
                UpcomingTripResult trip = trips.get(index);
                int rowY = rowTop + index * 54;
                graphics.drawRect(MARGIN, rowY, CONTENT_WIDTH, 50);
                graphics.setFont(BOLD);
                graphics.drawString((index + 1) + ".", MARGIN + 6, rowY + 20);
                String time = trip.arrivalTime() == null
                        ? formatTime(trip.scheduledArrivalTime())
                        : formatTime(trip.arrivalTime());
                graphics.setFont(ARRIVAL_TIME.deriveFont(largeTypography ? 24f : 22f));
                graphics.drawString(time, MARGIN + 28, rowY + 26);
                graphics.setFont(SMALL);
                graphics.drawString(
                        trip.arrivalTime() == null ? "THEORIQUE" : "TEMPS REEL",
                        MARGIN + 28,
                        rowY + (largeTypography ? 42 : 40));
                drawDownstreamArrivals(graphics, trip.downstreamArrivals(), rowY, largeTypography);
            }
        }
    }

    private void drawStatePanel(Graphics2D graphics, List<UpcomingTripResult> trips, int boxTop) {
        int delayPanelWidth = 94;
        int panelHeight = 25;
        int delayPanelX = WIDTH - MARGIN - delayPanelWidth;
        graphics.setColor(Color.BLACK);
        graphics.drawRect(delayPanelX, boxTop, delayPanelWidth, panelHeight);
        graphics.fillRect(delayPanelX + 1, boxTop + 1, delayPanelWidth - 1, 10);
        graphics.setColor(Color.WHITE);
        graphics.setFont(SMALL.deriveFont(Font.BOLD, 9f));
        graphics.drawString("ÉTAT", delayPanelX + 4, boxTop + 9);
        graphics.setColor(Color.BLACK);
        graphics.setFont(SMALL.deriveFont(Font.BOLD, 11f));
        String delay = trips == null
                ? null
                : trips.stream()
                        .filter(trip -> trip.arrivalTime() != null || trip.departureTime() != null)
                        .map(this::delayLabel)
                        .filter(value -> value != null)
                        .findFirst()
                        .orElse(null);
        drawFitted(
                graphics,
                delay == null ? "--" : delay,
                delayPanelX + 4,
                centeredTextBaseline(graphics, boxTop + 11, panelHeight - 11),
                delayPanelWidth - 8);
    }

    private int centeredTextBaseline(Graphics2D graphics, int boxTop, int boxHeight) {
        FontMetrics metrics = graphics.getFontMetrics();
        return (boxTop + boxTop + boxHeight - 1 + metrics.getAscent() - metrics.getDescent()) / 2;
    }

    private void drawDownstreamArrivals(
            Graphics2D graphics,
            List<DownstreamStopArrivalResult> arrivals,
            int rowTop,
            boolean largeTypography) {
        if (arrivals == null || arrivals.isEmpty()) {
            return;
        }
        int startX = MARGIN + (largeTypography ? 116 : 112);
        if (largeTypography) {
            graphics.setColor(Color.BLACK);
            graphics.drawLine(startX - 5, rowTop + 4, startX - 5, rowTop + 46);
        }
        int availableWidth = WIDTH - MARGIN - startX;
        int columnWidth = availableWidth / arrivals.size();
        for (int index = 0; index < arrivals.size(); index++) {
            DownstreamStopArrivalResult arrival = arrivals.get(index);
            int x = startX + index * columnWidth;
            graphics.setFont(SMALL);
            drawFitted(graphics, arrival.stopName(), x, rowTop + 13, columnWidth - 4);
            graphics.setFont(SMALL.deriveFont(Font.BOLD, largeTypography ? 22f : 12f));
            String time = arrival.arrivalTime() == null
                    ? formatTime(arrival.scheduledArrivalTime())
                    : formatTime(arrival.arrivalTime());
            graphics.drawString(time, x, rowTop + (largeTypography ? 39 : 30));
        }
    }

    private void drawWeather(Graphics2D graphics, WeatherForecastResult weather, int top) {
        graphics.setColor(Color.BLACK);
        graphics.drawLine(MARGIN, top, WIDTH - MARGIN, top);
        int tileTop = top + 1;
        int tileWidth = CONTENT_WIDTH / 4;
        for (int index = 0; index < 4; index++) {
            int x = MARGIN + index * tileWidth;
            if (index > 0) {
                graphics.drawLine(x, tileTop, x, HEIGHT - 4);
            }
            graphics.setFont(SMALL.deriveFont(Font.BOLD));
            drawFitted(
                    graphics,
                    new String[] {"ACTUEL", "MATIN", "APRES-MIDI", "SOIR"}[index],
                    x + 4,
                    tileTop + 10,
                    tileWidth - 8);
            graphics.setFont(NORMAL);
            String temperature;
            String description;
            String rain;
            int weatherCode;
            if (index == 0) {
                temperature = temperature(weather.current().temperatureCelsius());
                description = weather.current().description();
                rain = String.format(Locale.ROOT, "%.1f mm", weather.current().precipitationMillimeters());
                weatherCode = weather.current().weatherCode();
            } else {
                PeriodForecast period = period(weather, index);
                temperature = temperature(period.averageTemperatureCelsius());
                description = period.description();
                rain = "Pluie " + period.maximumPrecipitationProbabilityPercent() + "%";
                weatherCode = period.weatherCode();
            }
            drawWeatherIcon(graphics, weatherCode, x + 6, tileTop + 12);
            graphics.drawString(temperature, x + 36, tileTop + 27);
            graphics.setFont(SMALL);
            drawWrapped(graphics, safe(description), x + 4, tileTop + 48, tileWidth - 8, 9, 2);
            graphics.drawString(rain, x + 4, HEIGHT - 6);
        }
    }

    private void drawWeatherIcon(Graphics2D graphics, int weatherCode, int x, int y) {
        if (weatherCode == 0) {
            drawSun(graphics, x + 8, y + 10);
        } else if (weatherCode == 1 || weatherCode == 2) {
            drawSun(graphics, x + 7, y + 8);
            drawCloud(graphics, x + 1, y + 8);
        } else if (weatherCode == 45 || weatherCode == 48) {
            drawFog(graphics, x, y);
        } else if (weatherCode >= 95) {
            drawCloud(graphics, x, y + 1);
            drawLightning(graphics, x + 8, y + 12);
            if (weatherCode >= 96) {
                drawRain(graphics, x + 1, y + 14, 1);
            }
        } else if ((weatherCode >= 71 && weatherCode <= 86) || weatherCode == 77) {
            drawCloud(graphics, x, y + 1);
            drawSnowflake(graphics, x + 4, y + 16);
            drawSnowflake(graphics, x + 13, y + 16);
        } else if ((weatherCode >= 51 && weatherCode <= 67)
                || (weatherCode >= 80 && weatherCode <= 82)) {
            drawCloud(graphics, x, y + 1);
            drawRain(graphics, x + 2, y + 14, 3);
        } else {
            drawCloud(graphics, x, y + 3);
        }
    }

    private void drawSun(Graphics2D graphics, int centerX, int centerY) {
        graphics.setColor(Color.BLACK);
        graphics.drawOval(centerX - 4, centerY - 4, 8, 8);
        graphics.drawLine(centerX, centerY - 8, centerX, centerY - 6);
        graphics.drawLine(centerX, centerY + 6, centerX, centerY + 8);
        graphics.drawLine(centerX - 8, centerY, centerX - 6, centerY);
        graphics.drawLine(centerX + 6, centerY, centerX + 8, centerY);
        graphics.drawLine(centerX - 6, centerY - 6, centerX - 5, centerY - 5);
        graphics.drawLine(centerX + 5, centerY + 5, centerX + 6, centerY + 6);
        graphics.drawLine(centerX + 5, centerY - 5, centerX + 6, centerY - 6);
        graphics.drawLine(centerX - 6, centerY + 6, centerX - 5, centerY + 5);
    }

    private void drawCloud(Graphics2D graphics, int x, int y) {
        graphics.setColor(Color.WHITE);
        graphics.fillOval(x + 2, y + 5, 12, 9);
        graphics.fillOval(x + 7, y + 1, 11, 13);
        graphics.fillOval(x + 13, y + 6, 10, 8);
        graphics.fillRect(x + 6, y + 8, 14, 6);
        graphics.setColor(Color.BLACK);
        graphics.drawArc(x + 2, y + 5, 12, 9, 90, 180);
        graphics.drawArc(x + 7, y + 1, 11, 13, 0, 180);
        graphics.drawArc(x + 13, y + 6, 10, 8, 0, 90);
        graphics.drawLine(x + 5, y + 14, x + 19, y + 14);
    }

    private void drawFog(Graphics2D graphics, int x, int y) {
        drawCloud(graphics, x, y);
        graphics.drawLine(x + 2, y + 17, x + 19, y + 17);
        graphics.drawLine(x + 5, y + 20, x + 16, y + 20);
    }

    private void drawRain(Graphics2D graphics, int x, int y, int drops) {
        for (int index = 0; index < drops; index++) {
            int dropX = x + index * 7;
            graphics.drawLine(dropX + 2, y, dropX, y + 4);
        }
    }

    private void drawSnowflake(Graphics2D graphics, int centerX, int centerY) {
        graphics.drawLine(centerX - 3, centerY, centerX + 3, centerY);
        graphics.drawLine(centerX, centerY - 3, centerX, centerY + 3);
        graphics.drawLine(centerX - 2, centerY - 2, centerX + 2, centerY + 2);
        graphics.drawLine(centerX - 2, centerY + 2, centerX + 2, centerY - 2);
    }

    private void drawLightning(Graphics2D graphics, int x, int y) {
        graphics.drawLine(x + 4, y, x, y + 6);
        graphics.drawLine(x, y + 6, x + 4, y + 6);
        graphics.drawLine(x + 4, y + 6, x + 1, y + 12);
    }

    private PeriodForecast period(WeatherForecastResult weather, int index) {
        return switch (index) {
            case 1 -> weather.morning();
            case 2 -> weather.afternoon();
            default -> weather.evening();
        };
    }

    private String delayLabel(UpcomingTripResult trip) {
        Integer delaySeconds = trip.arrivalDelaySeconds() != null
                ? trip.arrivalDelaySeconds()
                : trip.departureDelaySeconds();
        if (delaySeconds == null && trip.arrivalTime() != null && trip.scheduledArrivalTime() != null) {
            delaySeconds = (int) Duration.between(
                    trip.scheduledArrivalTime(),
                    trip.arrivalTime()).toSeconds();
        }
        if (delaySeconds == null && trip.departureTime() != null && trip.scheduledDepartureTime() != null) {
            delaySeconds = (int) Duration.between(
                    trip.scheduledDepartureTime(),
                    trip.departureTime()).toSeconds();
        }
        if (delaySeconds == null) {
            return null;
        }
        long minutes = Math.round(delaySeconds / 60.0);
        if (minutes == 0) {
            return "A l'heure";
        }
        return (minutes > 0 ? "+" : "") + minutes + " min";
    }

    private String formatTime(Instant time) {
        return time == null ? "--:--" : TIME_FORMAT.format(time.atZone(DISPLAY_ZONE));
    }

    private String temperature(double value) {
        return String.format(Locale.ROOT, "%.0f C", value);
    }

    private void drawWrapped(
            Graphics2D graphics,
            String text,
            int x,
            int baseline,
            int width,
            int lineHeight,
            int maximumLines) {
        FontMetrics metrics = graphics.getFontMetrics();
        List<String> lines = wrappedLines(text, metrics, width);
        for (int index = 0; index < Math.min(maximumLines, lines.size()); index++) {
            drawFitted(graphics, lines.get(index), x, baseline + index * lineHeight, width);
        }
    }

    private void drawWrappedCentered(
            Graphics2D graphics,
            String text,
            int x,
            int top,
            int height,
            int width,
            int lineHeight,
            int maximumLines) {
        FontMetrics metrics = graphics.getFontMetrics();
        List<String> lines = wrappedLines(text, metrics, width);
        int visibleLines = Math.min(maximumLines, lines.size());
        int blockHeight = metrics.getAscent() + metrics.getDescent() + (visibleLines - 1) * lineHeight;
        int firstBaseline = top + (height - blockHeight) / 2 + metrics.getAscent();
        for (int index = 0; index < visibleLines; index++) {
            drawFitted(graphics, lines.get(index), x, firstBaseline + index * lineHeight, width);
        }
    }

    private List<String> wrappedLines(String text, FontMetrics metrics, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (metrics.stringWidth(candidate) > width && !line.isEmpty()) {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(candidate);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    private void drawFitted(Graphics2D graphics, String value, int x, int y, int width) {
        String text = safe(value);
        FontMetrics metrics = graphics.getFontMetrics();
        while (!text.isEmpty() && metrics.stringWidth(text) > width) {
            text = text.substring(0, text.length() - 1);
        }
        graphics.drawString(text, x, y);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
