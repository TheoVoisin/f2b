package fr.filbleu.tripupdates.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.filbleu.tripupdates.api.dto.Device;
import fr.filbleu.tripupdates.api.dto.DeviceInfosResult;
import fr.filbleu.tripupdates.api.dto.DownstreamStopArrivalResult;
import fr.filbleu.tripupdates.api.dto.LineStatusResult;
import fr.filbleu.tripupdates.api.dto.UpcomingTripResult;
import fr.filbleu.tripupdates.api.dto.WeatherForecastResult;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class EpaperDisplayRendererTest {

    @Test
    void rendersFourHundredByThreeHundredBlackAndWhitePngWithAlertsAndDelay() throws Exception {
        EpaperDisplayRenderer renderer = new EpaperDisplayRenderer();

        byte[] png = renderer.render(deviceInfosWithAlertAndDelay());
        var image = ImageIO.read(new ByteArrayInputStream(png));

        assertEquals(400, image.getWidth());
        assertEquals(300, image.getHeight());
        boolean hasBlackPixel = false;
        boolean hasWhitePixel = false;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getRGB(x, y) & 0x00ffffff;
                assertTrue(color == 0x000000 || color == 0xffffff);
                hasBlackPixel |= color == 0x000000;
                hasWhitePixel |= color == 0xffffff;
            }
        }
        assertTrue(hasBlackPixel);
        assertTrue(hasWhitePixel);
        assertTrue(countBlackPixels(image, 16, 220, 25, 24) > 10);
        assertTrue(countBlackPixels(image, 299, 75, 84, 24) > 10);
        assertAlertTextHasNoBorder(image);
        assertEquals(0x000000, image.getRGB(25, 233) & 0x00ffffff);
        assertPassageAreaIsExpandedAboveCompactWeather(image);
        assertWeatherDescriptionUsesSecondLine(image);
    }

    @Test
    void keepsNoAlertsMessageSeparateFromUpcomingTripsTitle() throws Exception {
        EpaperDisplayRenderer renderer = new EpaperDisplayRenderer();
        DeviceInfosResult infos = deviceInfosWithAlertAndDelay();
        LineStatusResult noAlerts = new LineStatusResult(
                "2",
                "NO_PUBLISHED_ALERTS",
                true,
                Instant.parse("2026-10-19T09:00:00Z"),
                Instant.parse("2026-10-19T09:00:00Z"),
                List.of());
        DeviceInfosResult withoutAlerts = new DeviceInfosResult(
                infos.device(),
                infos.trips(),
                noAlerts,
                infos.weather());

        BufferedImage rendered = ImageIO.read(new ByteArrayInputStream(renderer.render(withoutAlerts)));
        assertPassageAreaIsExpandedAboveCompactWeather(rendered);
        assertAlertTextHasNoBorder(rendered);
    }

    @Test
    void standardV2ExposesItsOwnIdentityAndUsesTheStandardPngRenderer() throws Exception {
        StandardV2DisplayRenderer renderer = new StandardV2DisplayRenderer(new EpaperDisplayRenderer());

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(renderer.render(deviceInfosWithAlertAndDelay())));

        assertEquals("standard-v2", renderer.id());
        assertEquals("Standard V2", renderer.name());
        assertEquals(MediaType.IMAGE_PNG, renderer.contentType());
        assertEquals(400, image.getWidth());
        assertEquals(300, image.getHeight());
    }

    @Test
    void standardV2UsesLargerClockAndDownstreamArrivalTimes() throws Exception {
        EpaperDisplayRenderer standardRenderer = new EpaperDisplayRenderer();
        StandardV2DisplayRenderer standardV2Renderer = new StandardV2DisplayRenderer(standardRenderer);
        DeviceInfosResult infos = deviceInfosWithAlertAndDelay();

        BufferedImage standard = ImageIO.read(new ByteArrayInputStream(standardRenderer.render(infos)));
        BufferedImage standardV2 = ImageIO.read(new ByteArrayInputStream(standardV2Renderer.render(infos)));

        assertTrue(countWhitePixels(standardV2, 12, 0, 85, 31) > countWhitePixels(standard, 12, 0, 85, 31));
        assertTrue(countWhitePixels(standard, 100, 0, 200, 31) > countWhitePixels(standardV2, 100, 0, 200, 31));
        assertStandardV2ClockIsLeftAndCenteredInHeader(standardV2);
        assertEquals(0xffffff, standard.getRGB(123, 120) & 0x00ffffff);
        assertEquals(0x000000, standardV2.getRGB(123, 120) & 0x00ffffff);
        assertEquals(0xffffff, standardV2.getRGB(124, 120) & 0x00ffffff);
        assertTrue(countBlackPixels(standardV2, 40, 105, 80, 27) > countBlackPixels(standard, 40, 105, 80, 27));
        assertTrue(countBlackPixels(standardV2, 128, 110, 62, 25) > countBlackPixels(standard, 124, 110, 62, 25));
        assertStandardV2ActiveAlertIsVerticallyCentered(standardV2);
    }

    @Test
    void emelRegistersAsAnInterfaceAndUsesTheStandardV2Layout() throws Exception {
        EpaperDisplayRenderer standardRenderer = new EpaperDisplayRenderer();
        EmelDisplayProperties properties = new EmelDisplayProperties();
        properties.setDailyMessages(List.of("Je pense à toi <3"));
        EmelDisplayRenderer emelRenderer = new EmelDisplayRenderer(standardRenderer, properties);

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(emelRenderer.render(deviceInfosWithAlertAndDelay())));

        assertEquals("emel", emelRenderer.id());
        assertEquals("Emel", emelRenderer.name());
        assertEquals(MediaType.IMAGE_PNG, emelRenderer.contentType());
        assertEquals(400, image.getWidth());
        assertEquals(300, image.getHeight());
        BufferedImage standard = ImageIO.read(new ByteArrayInputStream(standardRenderer.render(deviceInfosWithAlertAndDelay())));
        assertTrue(countWhitePixels(standard, 100, 0, 200, 31) > countWhitePixels(image, 100, 0, 200, 31));
        assertStandardV2ClockIsLeftAndCenteredInHeader(image);
        assertStandardV2ActiveAlertIsVerticallyCentered(image);
        DisplayInterfaceRegistry registry = new DisplayInterfaceRegistry(List.of(
                standardRenderer,
                new StandardV2DisplayRenderer(standardRenderer),
                emelRenderer));
        assertEquals(emelRenderer, registry.find("emel"));
    }

    @Test
    void emelUsesConfiguredSpecialDateMessagesAndRandomDailyMessages() {
        EmelDisplayProperties properties = new EmelDisplayProperties();
        properties.setDailyMessages(List.of("Phrase un", "Phrase deux"));
        EmelDisplayRenderer renderer = new EmelDisplayRenderer(new EpaperDisplayRenderer(), properties);

        assertEquals("On est le 17 <3", renderer.messageFor(LocalDate.of(2026, 10, 17)));
        assertEquals("Joyeux Anniversaire mon amour", renderer.messageFor(LocalDate.of(2026, 6, 20)));
        assertEquals("A l'année prochaine", renderer.messageFor(LocalDate.of(2026, 12, 31)));
        assertEquals("Bonne année les p'tits indiens", renderer.messageFor(LocalDate.of(2027, 1, 1)));
        assertEquals("Pense à souhaiter son anniversaire", renderer.messageFor(LocalDate.of(2026, 9, 6)));
        assertEquals("Plus qu'une semaine pour son cadeau", renderer.messageFor(LocalDate.of(2026, 8, 31)));
        assertTrue(properties.getDailyMessages().contains(renderer.messageFor(LocalDate.of(2026, 10, 18))));
    }

    @Test
    void emelDisplaysItsMessageOnlyWhenNoAlertsArePublished() throws Exception {
        EpaperDisplayRenderer standardRenderer = new EpaperDisplayRenderer();
        EmelDisplayProperties properties = new EmelDisplayProperties();
        properties.setDailyMessages(List.of("Je pense à toi <3"));
        EmelDisplayRenderer emelRenderer = new EmelDisplayRenderer(standardRenderer, properties);
        DeviceInfosResult infos = deviceInfosWithAlertAndDelay();

        BufferedImage standardWithAlert = ImageIO.read(new ByteArrayInputStream(standardRenderer.renderStandardV2(infos)));
        BufferedImage emelWithAlert = ImageIO.read(new ByteArrayInputStream(emelRenderer.render(infos)));
        assertRegionsEqual(standardWithAlert, emelWithAlert, 249, 39, 139, 33);

        LineStatusResult noAlerts = new LineStatusResult(
                "2",
                "NO_PUBLISHED_ALERTS",
                true,
                Instant.parse("2026-10-19T09:00:00Z"),
                Instant.parse("2026-10-19T09:00:00Z"),
                List.of());
        DeviceInfosResult withoutAlerts = new DeviceInfosResult(
                infos.device(),
                infos.trips(),
                noAlerts,
                infos.weather());
        BufferedImage standardWithoutAlerts =
                ImageIO.read(new ByteArrayInputStream(standardRenderer.renderStandardV2(withoutAlerts)));
        BufferedImage emelWithoutAlerts = ImageIO.read(new ByteArrayInputStream(emelRenderer.render(withoutAlerts)));
        assertTrue(countBlackPixels(emelWithoutAlerts, 249, 39, 139, 33) > 0);
        assertTrue(!imagesEqual(standardWithoutAlerts, emelWithoutAlerts));

        LineStatusResult unavailableStatus = new LineStatusResult(
                "2",
                "FEED_UNAVAILABLE",
                false,
                null,
                null,
                List.of());
        DeviceInfosResult withUnavailableFeed = new DeviceInfosResult(
                infos.device(),
                infos.trips(),
                unavailableStatus,
                infos.weather());
        BufferedImage standardWithUnavailableFeed =
                ImageIO.read(new ByteArrayInputStream(standardRenderer.renderStandardV2(withUnavailableFeed)));
        BufferedImage emelWithUnavailableFeed =
                ImageIO.read(new ByteArrayInputStream(emelRenderer.render(withUnavailableFeed)));
        assertRegionsEqual(standardWithUnavailableFeed, emelWithUnavailableFeed, 249, 39, 139, 33);
    }

    private void assertRegionsEqual(
            BufferedImage expected, BufferedImage actual, int x, int y, int width, int height) {
        for (int pixelY = y; pixelY < y + height; pixelY++) {
            for (int pixelX = x; pixelX < x + width; pixelX++) {
                assertEquals(expected.getRGB(pixelX, pixelY), actual.getRGB(pixelX, pixelY));
            }
        }
    }

    private boolean imagesEqual(BufferedImage first, BufferedImage second) {
        if (first.getWidth() != second.getWidth() || first.getHeight() != second.getHeight()) {
            return false;
        }
        for (int y = 0; y < first.getHeight(); y++) {
            for (int x = 0; x < first.getWidth(); x++) {
                if (first.getRGB(x, y) != second.getRGB(x, y)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void assertStandardV2ActiveAlertIsVerticallyCentered(BufferedImage image) {
        long pixelCount = 0;
        double weightedY = 0;
        for (int y = 39; y < 72; y++) {
            for (int x = 249; x < 388; x++) {
                if ((image.getRGB(x, y) & 0x00ffffff) == 0x000000) {
                    pixelCount++;
                    weightedY += y;
                }
            }
        }
        assertTrue(pixelCount > 0);
        assertTrue(Math.abs(weightedY / pixelCount - 55.5) <= 2.5);
    }

    private void assertStandardV2ClockIsLeftAndCenteredInHeader(BufferedImage image) {
        int minX = image.getWidth();
        int minY = image.getHeight();
        int maxY = -1;
        for (int y = 0; y < 39; y++) {
            for (int x = 0; x < 87; x++) {
                if ((image.getRGB(x, y) & 0x00ffffff) == 0xffffff) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        assertTrue(minX < 12);
        assertTrue(Math.abs((minY + maxY) / 2.0 - 19.5) <= 2.5);
    }

    private void assertAlertTextHasNoBorder(BufferedImage image) {
        assertEquals(0xffffff, image.getRGB(249, 35) & 0x00ffffff);
        assertEquals(0xffffff, image.getRGB(388, 35) & 0x00ffffff);
        assertEquals(0xffffff, image.getRGB(249, 59) & 0x00ffffff);
        assertEquals(0xffffff, image.getRGB(388, 59) & 0x00ffffff);
        assertTrue(countBlackPixels(image, 249, 35, 139, 24) > 10);
    }

    private void assertPassageAreaIsExpandedAboveCompactWeather(java.awt.image.BufferedImage image) {
        assertEquals(0x000000, image.getRGB(294, 74) & 0x00ffffff);
        assertEquals(0x000000, image.getRGB(387, 99) & 0x00ffffff);
        assertEquals(0x000000, image.getRGB(12, 101) & 0x00ffffff);
        assertEquals(0x000000, image.getRGB(12, 151) & 0x00ffffff);
        assertEquals(0x000000, image.getRGB(12, 220) & 0x00ffffff);
        assertTrue(countBlackPixels(image, 12, 80, 210, 16) > 30);
    }

    private void assertWeatherDescriptionUsesSecondLine(BufferedImage image) {
        for (int index = 1; index < 4; index++) {
            int x = 12 + index * (376 / 4);
            assertTrue(countBlackPixels(image, x + 4, 271, 376 / 4 - 8, 9) > 0);
        }
    }

    private int countBlackPixels(java.awt.image.BufferedImage image, int x, int y, int width, int height) {
        int count = 0;
        for (int pixelY = y; pixelY < y + height; pixelY++) {
            for (int pixelX = x; pixelX < x + width; pixelX++) {
                if ((image.getRGB(pixelX, pixelY) & 0x00ffffff) == 0) {
                    count++;
                }
            }
        }
        return count;
    }

    private int countWhitePixels(BufferedImage image, int x, int y, int width, int height) {
        int count = 0;
        for (int pixelY = y; pixelY < y + height; pixelY++) {
            for (int pixelX = x; pixelX < x + width; pixelX++) {
                if ((image.getRGB(pixelX, pixelY) & 0x00ffffff) == 0xffffff) {
                    count++;
                }
            }
        }
        return count;
    }

    private DeviceInfosResult deviceInfosWithAlertAndDelay() {
        UUID uuid = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        Device device = new Device(uuid, "Lobby display", "2", "Centre", "STOP-1", "37000");
        LineStatusResult.Alert alert = new LineStatusResult.Alert(
                "alert-1",
                null,
                "DETOUR",
                "Travaux sur la ligne",
                "Arrêt non desservi jusqu'à demain",
                null,
                List.of(),
                List.of());
        LineStatusResult lineStatus = new LineStatusResult(
                "2",
                "ALERTS_PUBLISHED",
                true,
                Instant.parse("2026-10-19T09:00:00Z"),
                Instant.parse("2026-10-19T09:00:00Z"),
                List.of(alert));
        List<UpcomingTripResult> trips = List.of(
                new UpcomingTripResult(
                        "trip-1",
                        "realtime-1",
                        "2",
                        "Centre",
                        "STOP-1",
                        "Hôtel de Ville",
                        1,
                        Instant.parse("2026-10-19T10:00:00Z"),
                        Instant.parse("2026-10-19T10:00:00Z"),
                        Instant.parse("2026-10-19T10:05:00Z"),
                        300,
                        null,
                        null,
                        Instant.parse("2026-10-19T09:00:00Z"),
                        lineStatus,
                        List.of(
                                new DownstreamStopArrivalResult(
                                        "STOP-2",
                                        "Mairie",
                                        Instant.parse("2026-10-19T10:12:00Z"),
                                        null,
                                        null),
                                new DownstreamStopArrivalResult(
                                        "STOP-3",
                                        "Gare",
                                        Instant.parse("2026-10-19T10:20:00Z"),
                                        Instant.parse("2026-10-19T10:24:00Z"),
                                        240))));
        WeatherForecastResult.CurrentWeather current = new WeatherForecastResult.CurrentWeather(
                LocalDateTime.parse("2026-10-19T10:00"),
                14,
                13,
                60,
                0.2,
                10,
                1,
                "Ensoleillé");
        WeatherForecastResult.PeriodForecast period = new WeatherForecastResult.PeriodForecast(
                16,
                12,
                20,
                2,
                "Partiellement nuageux",
                20);
        WeatherForecastResult weather = new WeatherForecastResult(
                "37000",
                "Tours",
                LocalDate.parse("2026-10-19"),
                current,
                period,
                period,
                period);
        return new DeviceInfosResult(device, trips, lineStatus, weather);
    }
}
