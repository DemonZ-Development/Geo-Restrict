package zip.linuxaddict.georestrict;

import zip.linuxaddict.georestrict.events.SeasonalEvent;
import zip.linuxaddict.georestrict.events.SeasonalEvents;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class StartupMessages {

    private static final String BORDER = "=".repeat(60);
    private static final int UPDATE_COLOR = 75;

    private StartupMessages() {}

    public static List<String> build(GeoConfig config, File dataDir, LocalDate today) {
        List<String> lines = new ArrayList<>();
        GeoConfig.EventsSettings events = config == null ? null : config.events;

        if (events != null && events.enabled && today != null) {
            if (events.consoleWish) {
                SeasonalEvents.activeOn(today).ifPresent(event -> lines.addAll(eventBanner(event)));
            }
            if (events.consoleCountdown) {
                for (SeasonalEvents.Occurrence occurrence
                    : SeasonalEvents.upcoming(today, events.countdownDays)) {
                    lines.add(countdownLine(occurrence));
                }
            }
        }

        if (dataDir != null) {
            String before = UpdateNotice.storedVersion(dataDir);
            UpdateNotice.Outcome outcome = UpdateNotice.check(dataDir, PluginInfo.VERSION);
            if (outcome == UpdateNotice.Outcome.FIRST_INSTALL) {
                lines.add(ConsoleColors.boldColor256(UPDATE_COLOR,
                    "GeoRestrict first run: config.yml was created — pick BLOCKLIST or ALLOWLIST, add your countries, then run /georestrict setup in-game."));
            } else if (outcome == UpdateNotice.Outcome.UPDATED) {
                lines.addAll(updateLines(before, PluginInfo.VERSION));
            }
        }

        lines.add(supportLine());
        return lines;
    }

    private static List<String> eventBanner(SeasonalEvent event) {
        String border = ConsoleColors.color256(event.color256(), BORDER);
        return List.of(
            border,
            ConsoleColors.boldColor256(event.color256(), "★ " + event.shortWish().toUpperCase() + " ★"),
            ConsoleColors.bold(event.consoleWish()),
            border
        );
    }

    private static String countdownLine(SeasonalEvents.Occurrence occurrence) {
        String dayWord = occurrence.daysUntil == 1 ? "day" : "days";
        return ConsoleColors.boldColor256(occurrence.event.color256(),
            "★ " + occurrence.event.displayName() + " is in " + occurrence.daysUntil + " " + dayWord + "! ★");
    }

    private static List<String> updateLines(String before, String current) {
        List<String> lines = new ArrayList<>();
        lines.add(ConsoleColors.boldColor256(UPDATE_COLOR,
            "GeoRestrict updated! " + before + " -> " + current));
        lines.add(ConsoleColors.color256(UPDATE_COLOR, "What's new in this update:"));
        for (String line : UpdateNotice.changelogLines(before, current)) {
            lines.add(ConsoleColors.color256(UPDATE_COLOR, "  • " + line));
        }
        return lines;
    }

    public static String supportLine() {
        return ConsoleColors.boldColor256(213,
            "♥ Please support this project by joining our Discord: " + PluginInfo.SUPPORT_URL);
    }

    public static Optional<String> chatWish(GeoConfig config, LocalDate today, String playerName) {
        if (config == null || config.events == null || !config.events.enabled
            || !config.events.joinWish || today == null) {
            return Optional.empty();
        }
        return SeasonalEvents.activeOn(today).map(event ->
            "&b★ &f" + event.shortWish() + " &e" + (playerName == null ? "there" : playerName)
                + "&f! &7Demonz Development wishes you a wonderful day. &b★");
    }
}
