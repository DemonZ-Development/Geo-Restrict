package zip.linuxaddict.georestrict;

import org.junit.jupiter.api.Test;
import zip.linuxaddict.georestrict.events.SeasonalEvent;
import zip.linuxaddict.georestrict.events.SeasonalEvents;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateNoticeTest {

    private File tempDir() throws Exception {
        File dir = File.createTempFile("gr-update", "");
        dir.delete();
        dir.mkdirs();
        dir.deleteOnExit();
        return dir;
    }

    @Test
    void freshInstallShowsNothingAfterFirstMarkerWrite() throws Exception {
        File dir = tempDir();
        assertEquals(UpdateNotice.Outcome.FIRST_INSTALL, UpdateNotice.check(dir, "2.2.0"));
        assertEquals(UpdateNotice.Outcome.CURRENT, UpdateNotice.check(dir, "2.2.0"));
        assertEquals("2.2.0", UpdateNotice.storedVersion(dir));
    }

    @Test
    void updateIsReportedExactlyOnce() throws Exception {
        File dir = tempDir();
        Files.writeString(new File(dir, UpdateNotice.MARKER_FILE).toPath(), "2.1.0\n", StandardCharsets.UTF_8);
        assertEquals(UpdateNotice.Outcome.UPDATED, UpdateNotice.check(dir, "2.2.0"));
        assertEquals(UpdateNotice.Outcome.CURRENT, UpdateNotice.check(dir, "2.2.0"));
        List<String> lines = UpdateNotice.changelogLines("2.1.0", "2.2.0");
        assertTrue(lines.stream().anyMatch(l -> l.contains("stats")), lines.toString());
        assertTrue(lines.stream().anyMatch(l -> l.contains("Seasonal events")), lines.toString());
    }

    @Test
    void startupMessagesEndWithSupportLineAndCountdown() throws Exception {
        File dir = tempDir();
        GeoConfig config = new GeoConfig();
        List<String> lines = StartupMessages.build(config, dir, LocalDate.of(2026, 12, 12));
        String plain = ConsoleColors.strip(String.join("\n", lines));
        assertTrue(plain.contains("Christmas Day is in 13 days"), plain);
        assertTrue(plain.contains("support this project"), plain);
        assertTrue(plain.contains(PluginInfo.SUPPORT_URL), plain);
        assertTrue(plain.trim().endsWith(PluginInfo.SUPPORT_URL), plain);
        List<String> again = StartupMessages.build(config, dir, LocalDate.of(2026, 12, 12));
        String plainAgain = ConsoleColors.strip(String.join("\n", again));
        assertFalse(plainAgain.contains("first run"), plainAgain);
        assertFalse(plainAgain.contains("updated!"), plainAgain);
    }

    @Test
    void christmasDayBannerWishesPlayers() throws Exception {
        File dir = tempDir();
        List<String> lines = StartupMessages.build(new GeoConfig(), dir, LocalDate.of(2026, 12, 25));
        String plain = ConsoleColors.strip(String.join("\n", lines));
        assertTrue(plain.contains("MERRY CHRISTMAS"), plain);
        assertTrue(plain.contains("Demonz Development wishes"), plain);
        assertEquals(SeasonalEvent.CHRISTMAS,
            SeasonalEvents.activeOn(LocalDate.of(2026, 12, 25)).orElseThrow());
    }

    @Test
    void chatWishOnlyOnEventDay() {
        GeoConfig config = new GeoConfig();
        assertTrue(StartupMessages.chatWish(config, LocalDate.of(2026, 12, 25), "Alex")
            .orElseThrow().contains("Merry Christmas"));
        assertTrue(StartupMessages.chatWish(config, LocalDate.of(2026, 12, 26), "Alex").isEmpty());
        config.events.joinWish = false;
        assertTrue(StartupMessages.chatWish(config, LocalDate.of(2026, 12, 25), "Alex").isEmpty());
    }

    @Test
    void versionComparisonOrdersReleases() {
        assertTrue(Changelog.compareVersions("2.2.0", "2.1.0") > 0);
        assertTrue(Changelog.compareVersions("2.1.0", "2.2.0") < 0);
        assertEquals(0, Changelog.compareVersions("2.2.0", "v2.2.0"));
    }
}
