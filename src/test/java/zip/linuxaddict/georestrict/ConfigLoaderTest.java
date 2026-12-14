/*
 * GeoRestrict - High-performance geographic access control.
 * Copyright (C) 2026 Demonz Development (https://demonz.org)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package zip.linuxaddict.georestrict;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigLoaderTest {

    @Test
    void writesDefaultConfigOnFirstRun() throws Exception {
        File tmp = File.createTempFile("geo-config", ".yml");
        tmp.delete();
        GeoConfig config = ConfigLoader.load(tmp);
        assertNotNull(config);
        assertTrue(tmp.exists());
        assertTrue(tmp.length() > 0);
        assertEquals(GeoConfigConstants.CURRENT_VERSION, config.configVersion);
        assertFalse(config.blockLocalConnections);
        String generated = Files.readString(tmp.toPath(), StandardCharsets.UTF_8);
        assertTrue(generated.contains("# change gatewayUrl, gatewayToken"));
        assertTrue(!generated.contains("directFallbackEnabled:"));
        assertTrue(generated.contains(PluginInfo.DOCS_URL + "configuration"));
        assertTrue(generated.contains(PluginInfo.SUPPORT_URL));
        tmp.delete();
    }

    @Test
    void clampsOutOfRangeValues() throws Exception {
        File tmp = File.createTempFile("geo-config-clamp", ".yml");
        tmp.delete();
        ConfigLoader.load(tmp);
        Method clamp = ConfigLoader.class.getDeclaredMethod("clamp", int.class, int.class, int.class);
        clamp.setAccessible(true);
        assertEquals(1, clamp.invoke(null, -5, 1, 365));
        assertEquals(365, clamp.invoke(null, 9999, 1, 365));
        assertEquals(10, clamp.invoke(null, 10, 1, 365));
        tmp.delete();
    }

    @Test
    void normalizesHttpsGatewayUrl() throws Exception {
        File tmp = File.createTempFile("geo-config-https", ".yml");
        tmp.delete();
        GeoConfig config = ConfigLoader.load(tmp);
        assertTrue(config.gatewayUrl.startsWith("https://"));
        tmp.delete();
    }

    @Test
    void ignoresRetiredKeysFromOlderConfigs() throws Exception {
        File tmp = File.createTempFile("geo-config-legacy", ".yml");
        Files.writeString(tmp.toPath(),
            "configVersion: " + GeoConfigConstants.CURRENT_VERSION + "\n"
                + "gatewayUrl: https://example.test/\n"
                + "directFallbackEnabled: true\n",
            StandardCharsets.UTF_8);

        GeoConfig config = ConfigLoader.load(tmp);

        assertEquals("https://example.test/", config.gatewayUrl);
        String cleaned = Files.readString(tmp.toPath(), StandardCharsets.UTF_8);
        assertFalse(cleaned.contains("directFallbackEnabled"));
        assertTrue(cleaned.contains("gatewayUrl: https://example.test/"));
        tmp.delete();
    }

    @Test
    void unrelatedUnknownKeysStillFailClosedToDefaults() throws Exception {
        File tmp = File.createTempFile("geo-config-unknown", ".yml");
        Files.writeString(tmp.toPath(),
            "configVersion: " + GeoConfigConstants.CURRENT_VERSION + "\n"
                + "gatewayUrl: https://example.test/\n"
                + "unknownSetting: true\n",
            StandardCharsets.UTF_8);

        GeoConfig config = ConfigLoader.load(tmp);

        assertEquals(GeoConfigConstants.DEFAULT_GATEWAY_URL, config.gatewayUrl);
        tmp.delete();
    }

    @Test
    void migratesV4ConfigWithFloodgateAndLocalDefaults() throws Exception {
        File tmp = File.createTempFile("geo-config-v4", ".yml");
        Files.writeString(tmp.toPath(),
            "configVersion: 4\n"
                + "countryMode: BLOCKLIST\n"
                + "countries:\n"
                + "  - CN\n",
            StandardCharsets.UTF_8);

        GeoConfig config = ConfigLoader.load(tmp);

        assertEquals(GeoConfigConstants.CURRENT_VERSION, config.configVersion);
        assertTrue(config.floodgate.enabled);
        assertFalse(config.floodgate.bypassGeorestrict);
        assertFalse(config.floodgate.bypassVpnCheck);

        String migratedContent = Files.readString(tmp.toPath(), StandardCharsets.UTF_8);
        assertTrue(migratedContent.contains("configVersion: " + GeoConfigConstants.CURRENT_VERSION));
        assertTrue(migratedContent.contains("floodgate:"));
        assertFalse(config.blockLocalConnections);
        assertTrue(migratedContent.contains("blockLocalConnections: false"));
        tmp.delete();
    }

    @Test
    void migratesV5WithoutChangingRulesAndPreservesNewOverrides() throws Exception {
        File tmp = File.createTempFile("geo-config-v5", ".yml");
        Files.writeString(tmp.toPath(), "configVersion: 5\n"
            + "countryMode: ALLOWLIST\ncountries: [US]\n"
            + "gatewayUrl: https://example.test/\n"
            + "blockLocalConnections: true\nkickMessageLocalConnection: No LAN joins\n",
            StandardCharsets.UTF_8);
        GeoConfig config = ConfigLoader.load(tmp);
        GeoConfig reloaded = ConfigLoader.load(tmp);
        assertEquals(GeoConfigConstants.CURRENT_VERSION, config.configVersion);
        assertEquals(GeoConfig.RestrictionMode.ALLOWLIST, reloaded.countryMode);
        assertEquals(java.util.List.of("US"), reloaded.countries);
        assertEquals("https://example.test/", reloaded.gatewayUrl);
        assertTrue(reloaded.blockLocalConnections);
        assertEquals("No LAN joins", reloaded.kickMessageLocalConnection);
        tmp.delete();
    }

    @Test
    void normalizesEmptyLocalKickMessageAndNullFloodgateSettings() throws Exception {
        File tmp = File.createTempFile("geo-config-local", ".yml");
        Files.writeString(tmp.toPath(), "configVersion: " + GeoConfigConstants.CURRENT_VERSION
            + "\nblockLocalConnections: true\nkickMessageLocalConnection: null\nfloodgate: null\n",
            StandardCharsets.UTF_8);
        GeoConfig config = ConfigLoader.load(tmp);
        assertTrue(config.blockLocalConnections);
        assertEquals(new GeoConfig().kickMessageLocalConnection, config.kickMessageLocalConnection);
        assertNotNull(config.floodgate);
        tmp.delete();
    }

    @Test
    void migratesV6ConfigWithLoggingAndEventsDefaults() throws Exception {
        File tmp = File.createTempFile("geo-config-v6", ".yml");
        Files.writeString(tmp.toPath(),
            "configVersion: 6\ncountryMode: BLOCKLIST\ncountries: [US]\n", StandardCharsets.UTF_8);
        GeoConfig config = ConfigLoader.load(tmp);
        GeoConfig reloaded = ConfigLoader.load(tmp);
        assertEquals(GeoConfigConstants.CURRENT_VERSION, config.configVersion);
        assertEquals(7, config.configVersion);
        assertEquals(100, reloaded.logging.recentDecisions);
        assertTrue(reloaded.events.enabled);
        assertEquals(30, reloaded.events.countdownDays);
        String migrated = Files.readString(tmp.toPath(), StandardCharsets.UTF_8);
        assertTrue(migrated.contains("events:"));
        assertTrue(migrated.contains("countdownDays: 30"));
        assertTrue(migrated.contains("recentDecisions: 100"));
        tmp.delete();
    }

    @Test
    void tryLoadReportsParseFailureInsteadOfHidingIt() throws Exception {
        File tmp = File.createTempFile("geo-config-broken", ".yml");
        Files.writeString(tmp.toPath(), "configVersion: " + GeoConfigConstants.CURRENT_VERSION
            + "\nunknownSetting: true\n", StandardCharsets.UTF_8);
        ConfigLoader.LoadResult result = ConfigLoader.tryLoad(tmp);
        assertFalse(result.parseOk);
        assertNotNull(result.error);
        tmp.delete();
    }

    @Test
    void validateWarnsAboutEmptyAllowlistAndBadCountryCodes() {
        GeoConfig config = new GeoConfig();
        config.countryMode = GeoConfig.RestrictionMode.ALLOWLIST;
        config.countries = java.util.List.of();
        assertTrue(ConfigLoader.validate(config).stream()
            .anyMatch(w -> w.contains("every player will be blocked")));

        config.countries = java.util.List.of("ZZZ");
        assertTrue(ConfigLoader.validate(config).stream()
            .anyMatch(w -> w.contains("Unrecognized country code")));
    }

    @Test
    void bareAsnNumbersAreNormalizedWithPrefix() throws Exception {
        File tmp = File.createTempFile("geo-config-asn", ".yml");
        Files.writeString(tmp.toPath(), "configVersion: " + GeoConfigConstants.CURRENT_VERSION
            + "\nasnMode: BLOCKLIST\nasns: [15169, \"as13335\"]\n", StandardCharsets.UTF_8);
        GeoConfig config = ConfigLoader.load(tmp);
        assertEquals(java.util.List.of("AS15169", "AS13335"), config.asns);
        tmp.delete();
    }

    @Test
    void validateWarnsAboutInvalidOwnHostEntries() {
        GeoConfig config = new GeoConfig();
        config.blockOwnHostConnections = true;
        config.ownHostIps = java.util.List.of("not-an-ip");
        assertTrue(ConfigLoader.validate(config).stream()
            .anyMatch(w -> w.contains("ownHostIps entry")));

        config.ownHostIps = java.util.List.of("198.51.100.0/24");
        assertTrue(ConfigLoader.validate(config).stream()
            .noneMatch(w -> w.contains("ownHostIps entry")));

        config.ownHostIps = java.util.List.of();
        assertTrue(ConfigLoader.validate(config).stream()
            .anyMatch(w -> w.contains("behind NAT")));
    }

    @Test
    void generatedDefaultConfigDocumentsOwnHostBlocking() throws Exception {
        File tmp = File.createTempFile("geo-config-ownhost", ".yml");
        tmp.delete();
        GeoConfig config = ConfigLoader.load(tmp);
        assertFalse(config.blockOwnHostConnections);
        String generated = Files.readString(tmp.toPath(), StandardCharsets.UTF_8);
        assertTrue(generated.contains("blockOwnHostConnections: false"));
        assertTrue(generated.contains("ownHostIps: []"));
        tmp.delete();
    }

    @Test
    void generatedDefaultConfigDocumentsEventsAndLogging() throws Exception {
        File tmp = File.createTempFile("geo-config-events", ".yml");
        tmp.delete();
        ConfigLoader.load(tmp);
        String generated = Files.readString(tmp.toPath(), StandardCharsets.UTF_8);
        assertTrue(generated.contains("events:"));
        assertTrue(generated.contains("Christmas"));
        assertTrue(generated.contains("recentDecisions: 100"));
        tmp.delete();
    }
}
