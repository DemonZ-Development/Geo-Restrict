package zip.linuxaddict.georestrict;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Changelog {

    private static final Map<String, List<String>> ENTRIES = new LinkedHashMap<>();

    static {
        ENTRIES.put("2.1.0", List.of(
            "Native Pumpkin (Rust/WASI) plugin for Java and Bedrock admission",
            "Separate Fabric, Forge and NeoForge dedicated-server mods",
            "Opt-in blockLocalConnections and LOCAL country blocklist entry"
        ));
        ENTRIES.put("2.2.0", List.of(
            "New: /georestrict stats, recent, validate, testdiscord, help and setup",
            "check now explains exactly which rule blocked a player",
            "Safer reload: a broken config no longer silently replaces your rules",
            "Kick-message placeholders: %player% %country% %asn% %isp% %ip%",
            "Seasonal events: console countdowns and wishes for Christmas, Halloween, New Year and more"
        ));
    }

    private Changelog() {}

    public static List<String> versions() {
        return List.copyOf(ENTRIES.keySet());
    }

    public static List<String> linesFor(String version) {
        return ENTRIES.getOrDefault(version, List.of());
    }

    public static List<String> linesBetween(String storedVersion, String currentVersion) {
        if (storedVersion == null || currentVersion == null) return List.of();
        List<String> keys = new ArrayList<>(ENTRIES.keySet());
        Collections.sort(keys, Changelog::compareVersions);
        List<String> out = new ArrayList<>();
        for (String version : keys) {
            if (compareVersions(version, storedVersion) > 0
                && compareVersions(version, currentVersion) <= 0) {
                out.addAll(ENTRIES.get(version));
            }
        }
        return out;
    }

    public static int compareVersions(String left, String right) {
        int[] a = parse(left);
        int[] b = parse(right);
        int len = Math.max(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int av = i < a.length ? a[i] : 0;
            int bv = i < b.length ? b[i] : 0;
            if (av != bv) return Integer.compare(av, bv);
        }
        return 0;
    }

    private static int[] parse(String version) {
        if (version == null) return new int[0];
        String core = version.trim().replaceFirst("^v", "").split("[-+]", 2)[0];
        String[] parts = core.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException ex) {
                out[i] = 0;
            }
        }
        return out;
    }
}
