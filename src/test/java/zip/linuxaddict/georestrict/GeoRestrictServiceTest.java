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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

class GeoRestrictServiceTest {

    private GeoRestrictService service;
    private GeoCache cache;
    private GeoConfig config;
    private File tmpDir;

    @BeforeEach
    void setUp() throws Exception {
        tmpDir = File.createTempFile("grs-svc", "");
        tmpDir.delete();
        tmpDir.mkdirs();
        File cacheFile = new File(tmpDir, "cache.json");
        Logger log = LoggerFactory.getLogger("test");
        cache = new GeoCache(cacheFile, new com.google.gson.Gson(), log);
        cache.load();
        config = new GeoConfig();
        config.countries = Arrays.asList("CN", "RU");
        config.countryMode = GeoConfig.RestrictionMode.BLOCKLIST;
        config.asnMode = GeoConfig.RestrictionMode.DISABLED;
        config.vpnCheckEnabled = true;
        config.connectionTimeoutMs = 500;
        config.gatewayUrl = "http://127.0.0.1:1/";
        config.blockOnLookupFailure = true;
        service = new GeoRestrictService(config, log, cache);
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
        deleteRecursively(tmpDir);
    }

    private void deleteRecursively(File f) {
        if (f.isDirectory()) for (File c : f.listFiles()) deleteRecursively(c);
        f.delete();
    }

    @Test
    void privateIpAllowedByDefault() {
        GeoRestrictService.CheckResult r = service.checkIp("127.0.0.1", "tester").join();
        assertTrue(r.allowed);
    }

    @Test
    void geyserPublicSocketIsNotBlockedBecauseItsJavaTransportIsLocal() {
        java.util.UUID uuid = java.util.UUID.randomUUID();
        org.geysermc.geyser.api.GeyserApi.CONNECTIONS.put(uuid,
            new zip.linuxaddict.georestrict.floodgate.GeyserHandlerTest.Session());
        try {
            config.blockLocalConnections = true;
            config.floodgate.enabled = true;
            assertNull(service.checkLocalIp("127.0.0.1", "bedrock", uuid, false));
            config.floodgate.enabled = false;
            assertFalse(service.checkLocalIp("127.0.0.1", "bedrock", uuid, false).allowed);
        } finally {
            org.geysermc.geyser.api.GeyserApi.CONNECTIONS.clear();
        }
    }

    @Test
    void localBlockingRejectsLocalAddressesWithConfiguredReason() {
        config.blockLocalConnections = true;
        config.blockOnLookupFailure = false;
        config.kickMessageLocalConnection = "LAN joins disabled";
        for (String ip : new String[]{"127.0.0.1", "10.0.0.1", "::1", "fd00::1"}) {
            GeoRestrictService.CheckResult result = service.checkIp(ip, "tester").join();
            assertFalse(result.allowed, ip);
            assertEquals("LAN joins disabled", result.reason);
            assertEquals("LOCAL", result.info.countryCode);
        }
        assertEquals(0, cache.getStats().entryCount);
    }

    @Test
    void explicitBypassStillAllowsLocalConnections() {
        config.blockLocalConnections = true;
        assertTrue(service.checkIp("127.0.0.1", "tester", true).join().allowed);
    }

    @Test
    void synchronousLocalCheckDefersPublicAddressesAndPreservesBypass() {
        config.blockLocalConnections = true;
        service.shutdown();
        assertFalse(service.checkLocalIp("::1", "tester", null, false).allowed);
        assertTrue(service.checkLocalIp("127.0.0.1", "tester", null, true).allowed);
        assertNull(service.checkLocalIp("8.8.8.8", "tester", null, false));
        assertEquals(0, cache.getStats().entryCount);
    }

    @Test
    void localCountryBlocklistWorksWithoutEnablingTheNewFlag() {
        config.countries = Arrays.asList("LOCAL", "CN");
        GeoRestrictService.CheckResult result = service.checkIp("127.0.0.1", "tester").join();
        assertFalse(result.allowed);
        assertEquals(config.kickMessageCountry, result.reason);
        assertEquals("LOCAL", result.info.countryCode);
        config.countryMode = GeoConfig.RestrictionMode.DISABLED;
        assertTrue(service.checkIp("127.0.0.1", "tester").join().allowed);
    }

    @Test
    void localBlockingLeavesReservedAndInvalidInputsUnchanged() {
        config.blockLocalConnections = true;
        assertTrue(service.checkIp("100.64.0.1", "tester").join().allowed);
        assertTrue(service.checkIp("2001:db8::1", "tester").join().allowed);
        assertTrue(service.checkIp("not-an-ip", "tester").join().allowed);
    }

    @Test
    void reloadCanEnableAndDisableLocalBlocking() {
        GeoConfig enabled = new GeoConfig();
        enabled.blockLocalConnections = true;
        service.setConfig(enabled);
        assertFalse(service.checkIp("192.168.1.1", "tester").join().allowed);
        service.setConfig(new GeoConfig());
        assertTrue(service.checkIp("192.168.1.1", "tester").join().allowed);
    }

    @Test
    void reservedPublicLookingIpNeverLeavesThePlugin() {
        GeoRestrictService.CheckResult r = service.checkIp("100.64.0.1", "tester").join();
        assertTrue(r.allowed);
    }

    @Test
    void invalidIpAlwaysAllowed() {
        GeoRestrictService.CheckResult r = service.checkIp("not-an-ip", "tester").join();
        assertTrue(r.allowed);
    }

    @Test
    void bypassAlwaysAllowed() {
        GeoRestrictService.CheckResult r = service.checkIp("8.8.8.8", "tester", true).join();
        assertTrue(r.allowed);
    }

    @Test
    void blockedIpIsDeniedWhenFallbackFails() {
        GeoRestrictService.CheckResult r = service.checkIp("8.8.8.8", "tester", false).join();
        assertFalse(r.allowed);
    }

    private GeoResponse seedCache(String ip, String country, String asn, String asName) {
        GeoResponse response = new GeoResponse();
        response.ip = ip;
        response.countryCode = country;
        response.countryName = country;
        response.asn = asn;
        response.asName = asName;
        cache.put(ip, response, 1000);
        return response;
    }

    @Test
    void decisionReasonsIdentifyTheFiringRule() {
        config.kickMessageCountry = "%player% from %country% (%isp%) is not allowed";
        seedCache("8.8.8.8", "CN", "AS4134", "Example Telecom");
        GeoRestrictService.CheckResult country = service.checkIp("8.8.8.8", "tester").join();
        assertFalse(country.allowed);
        assertEquals(DecisionReason.COUNTRY_BLOCKED, country.reasonCode);
        assertTrue(country.fromCache);
        assertEquals("tester from CN (Example Telecom) is not allowed", country.reason);

        seedCache("1.1.1.1", "US", "AS13335", "Proton VPN");
        GeoRestrictService.CheckResult vpn = service.checkIp("1.1.1.1", "tester").join();
        assertEquals(DecisionReason.VPN_FLAGGED, vpn.reasonCode);
        assertTrue(vpn.detail.contains("\"vpn\""), vpn.detail);
        assertTrue(vpn.detail.contains("Proton VPN"), vpn.detail);

        assertEquals(DecisionReason.BYPASS, service.checkIp("9.9.9.9", "tester", true).join().reasonCode);
        assertEquals(DecisionReason.LOOKUP_FAILED,
            service.checkIp("8.8.4.4", "tester", false).join().reasonCode);
    }

    @Test
    void statsAndRecentDecisionsReflectChecks() {
        seedCache("8.8.8.8", "CN", "AS4134", "Example Telecom");
        service.checkIp("8.8.8.8", "tester").join();
        service.checkIp("127.0.0.1", "tester").join();

        GeoStats stats = service.getStats();
        assertEquals(2, stats.checks);
        assertEquals(1, stats.allowed);
        assertEquals(1, stats.blockedBy(DecisionReason.COUNTRY_BLOCKED));
        assertEquals(1, stats.cacheHits);

        java.util.List<DecisionLog.RecentDecision> recent = service.getDecisionLog().recent(10);
        assertEquals(2, recent.size());
        assertEquals(DecisionReason.ALLOWED, recent.get(0).reason);
        assertEquals("127.0.x.x", recent.get(0).ip);

        service.resetStats();
        assertEquals(0, service.getStats().checks);
        assertEquals(0, service.getStats().cacheHits);
    }

    @Test
    void ownHostBlockingRejectsConfiguredIpsAndCidrs() {
        config.blockOwnHostConnections = true;
        config.kickMessageOwnHostConnection = "No bots from this host (%ip%)";
        config.ownHostIps = Arrays.asList("203.0.113.10", "198.51.100.0/24");

        GeoRestrictService.CheckResult explicit = service.checkIp("203.0.113.10", "tester").join();
        assertFalse(explicit.allowed);
        assertEquals(DecisionReason.OWN_HOST_BLOCKED, explicit.reasonCode);
        assertEquals("No bots from this host (203.0.113.10)", explicit.reason);

        GeoRestrictService.CheckResult cidr = service.checkIp("198.51.100.7", "tester").join();
        assertEquals(DecisionReason.OWN_HOST_BLOCKED, cidr.reasonCode);

        GeoRestrictService.CheckResult outside = service.checkIp("198.51.101.7", "tester").join();
        assertTrue(outside.reasonCode != DecisionReason.OWN_HOST_BLOCKED);
    }

    @Test
    void ownHostBlockingIsOffByDefault() {
        config.kickMessageOwnHostConnection = "No bots from this host";
        config.ownHostIps = Arrays.asList("203.0.113.10");
        GeoRestrictService.CheckResult result = service.checkIp("203.0.113.10", "tester").join();
        assertTrue(result.reasonCode != DecisionReason.OWN_HOST_BLOCKED);
    }

    @Test
    void placeholdersFallBackToUnknownWithoutInfo() {
        assertEquals("Unknown/Unknown",
            GeoRestrictService.applyPlaceholders("%country%/%asn%", null, null));
        assertEquals("plain text", GeoRestrictService.applyPlaceholders("plain text", null, "alex"));
    }
}
