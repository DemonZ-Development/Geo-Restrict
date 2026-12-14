package zip.linuxaddict.georestrict;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

public final class UpdateNotice {

    public enum Outcome {
        FIRST_INSTALL,
        UPDATED,
        CURRENT
    }

    public static final String MARKER_FILE = "last-version.txt";

    private UpdateNotice() {}

    public static Outcome check(File dataDir, String currentVersion) {
        File marker = new File(dataDir, MARKER_FILE);
        String stored = read(marker);
        if (stored == null || stored.isBlank()) {
            write(marker, currentVersion);
            return Outcome.FIRST_INSTALL;
        }
        if (stored.trim().equals(currentVersion)) {
            return Outcome.CURRENT;
        }
        write(marker, currentVersion);
        return Outcome.UPDATED;
    }

    public static String storedVersion(File dataDir) {
        String stored = read(new File(dataDir, MARKER_FILE));
        return stored == null ? null : stored.trim();
    }

    public static List<String> changelogLines(String storedVersion, String currentVersion) {
        List<String> lines = Changelog.linesBetween(storedVersion, currentVersion);
        if (!lines.isEmpty()) return lines;
        return List.of("GeoRestrict was updated from " + storedVersion + " to " + currentVersion + ".");
    }

    private static String read(File marker) {
        try {
            if (!marker.exists()) return null;
            return Files.readString(marker.toPath(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            return null;
        }
    }

    private static void write(File marker, String version) {
        try {
            File parent = marker.getParentFile();
            if (parent != null) parent.mkdirs();
            Files.writeString(marker.toPath(), version + "\n", StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
