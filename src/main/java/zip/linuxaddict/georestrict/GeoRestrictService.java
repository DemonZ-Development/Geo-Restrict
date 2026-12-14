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

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class GeoRestrictService {

    private volatile GeoConfig config;
    private final Logger logger;
    private final GeoCache cache;
    private final Gson gson = new Gson();
    private final ExecutorService executor;
    private final ExecutorService discordExecutor;
    private final DecisionLog decisionLog = new DecisionLog(100);
    private final long startedAtMillis = System.currentTimeMillis();
    private final AtomicLong checks = new AtomicLong();
    private final AtomicLong allowedCount = new AtomicLong();
    private final AtomicLong gatewayErrors = new AtomicLong();
    private final AtomicLong gatewayTimeouts = new AtomicLong();
    private final AtomicLong latencyTotalMs = new AtomicLong();
    private final AtomicLong lastLatencyMs = new AtomicLong();
    private final EnumMap<DecisionReason, AtomicLong> byReason = new EnumMap<>(DecisionReason.class);
    private volatile java.util.Set<String> detectedOwnHostIps = java.util.Set.of();

    public GeoRestrictService(GeoConfig config, Logger logger, GeoCache cache) {
        this.config = config;
        this.logger = logger;
        this.cache = cache;
        for (DecisionReason reason : DecisionReason.values()) {
            byReason.put(reason, new AtomicLong());
        }
        decisionLog.setCapacity(recentCapacity(config));
        refreshDetectedOwnHostIps();
        this.executor = Executors.newFixedThreadPool(
            Math.max(1, config.lookupThreads), new LookupThreadFactory());
        this.discordExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "GeoRestrict-Discord");
            t.setDaemon(true);
            return t;
        });
    }

    public void setConfig(GeoConfig config) {
        this.config = config;
        decisionLog.setCapacity(recentCapacity(config));
        refreshDetectedOwnHostIps();
    }

    private void refreshDetectedOwnHostIps() {
        detectedOwnHostIps = NetworkUtils.localInterfaceIps();
    }

    boolean isOwnHostConnection(String ip, GeoConfig current) {
        if (current != null && current.ownHostIps != null) {
            for (String entry : current.ownHostIps) {
                if (NetworkUtils.matchesIpOrCidr(ip, entry)) return true;
            }
        }
        for (String ownIp : detectedOwnHostIps) {
            if (NetworkUtils.matchesIpOrCidr(ip, ownIp)) return true;
        }
        return false;
    }

    private static int recentCapacity(GeoConfig config) {
        if (config == null || config.logging == null) return 100;
        return Math.max(0, config.logging.recentDecisions);
    }

    public DecisionLog getDecisionLog() {
        return decisionLog;
    }

    public GeoStats getStats() {
        Map<DecisionReason, Long> snapshot = new EnumMap<>(DecisionReason.class);
        for (Map.Entry<DecisionReason, AtomicLong> e : byReason.entrySet()) {
            snapshot.put(e.getKey(), e.getValue().get());
        }
        long total = checks.get();
        GeoCache.CacheStats cacheStats = cache.getStats();
        return new GeoStats(startedAtMillis, total, allowedCount.get(), snapshot,
            cacheStats.hits, cacheStats.misses,
            gatewayErrors.get(), gatewayTimeouts.get(),
            lastLatencyMs.get(), total <= 0 ? 0 : latencyTotalMs.get() / total);
    }

    public void resetStats() {
        checks.set(0);
        allowedCount.set(0);
        gatewayErrors.set(0);
        gatewayTimeouts.set(0);
        latencyTotalMs.set(0);
        lastLatencyMs.set(0);
        for (AtomicLong counter : byReason.values()) counter.set(0);
        cache.resetStats();
    }

    private void recordDecision(CheckResult result, String ip, String playerName, long latencyMs) {
        checks.incrementAndGet();
        if (result.allowed) allowedCount.incrementAndGet();
        DecisionReason code = result.reasonCode == null ? DecisionReason.UNKNOWN : result.reasonCode;
        AtomicLong counter = byReason.get(code);
        if (counter != null) counter.incrementAndGet();
        latencyTotalMs.addAndGet(latencyMs);
        lastLatencyMs.set(latencyMs);
        GeoConfig current = config;
        String loggedIp = current != null && current.discord != null && current.discord.maskIp
            ? maskIp(ip) : ip;
        decisionLog.record(new DecisionLog.RecentDecision(
            System.currentTimeMillis(), playerName, loggedIp,
            result.info == null ? null : result.info.countryCode,
            result.info == null ? null : result.info.asn,
            result.allowed, code, result.fromCache));
    }

    public GeoCache getCache() {
        return cache;
    }

    public GeoConfig getConfig() {
        return config;
    }

    public void shutdown() {
        executor.shutdown();
        discordExecutor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
            if (!discordExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
                discordExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
            discordExecutor.shutdownNow();
        }
    }

    public CompletableFuture<CheckResult> checkIp(String ip, String playerName) {
        return checkIp(ip, playerName, null, false);
    }

    public CompletableFuture<CheckResult> checkIp(String ip, String playerName, boolean bypass) {
        return checkIp(ip, playerName, null, bypass);
    }

    public CompletableFuture<CheckResult> checkIp(String ip, String playerName, java.util.UUID uuid) {
        return checkIp(ip, playerName, uuid, false);
    }

    public CompletableFuture<CheckResult> checkIp(String ip, String playerName, java.util.UUID uuid, boolean bypass) {
        return CompletableFuture.supplyAsync(() -> checkIpNow(playerIp(ip, uuid), playerName, uuid, bypass), executor);
    }

    public CompletableFuture<GeoResponse> lookup(String ip) {
        return CompletableFuture.supplyAsync(() -> lookupNow(ip), executor);
    }

    public CheckResult checkLocalIp(String ip, String playerName, java.util.UUID uuid, boolean bypass) {
        String resolved = playerIp(ip, uuid);
        if (NetworkUtils.isValidPublicIp(resolved)) return null;
        return checkIpNow(resolved, playerName, uuid, bypass);
    }

    private String playerIp(String ip, java.util.UUID uuid) {
        return config.floodgate.enabled
            ? zip.linuxaddict.georestrict.floodgate.GeyserHandler.playerIp(uuid, ip) : ip;
    }

    public GeoResponse lookupNow(String ip) {
        if (!NetworkUtils.isValidPublicIp(ip)) {
            return null;
        }
        GeoConfig current = config;
        GeoResponse cached = cache.get(ip, current.cacheTtlDays);
        if (cached != null) {
            return cached;
        }
        GeoResponse response = fetchFromGateway(ip);
        if (response != null) {
            cache.put(ip, response, current.maxCacheEntries);
        }
        return response;
    }

    private CheckResult checkIpNow(String ip, String playerName, java.util.UUID uuid, boolean bypass) {
        long startNanos = System.nanoTime();
        CheckResult result = doCheckIpNow(ip, playerName, uuid, bypass);
        long latencyMs = Math.max(0, (System.nanoTime() - startNanos) / 1_000_000L);
        result.latencyMs = latencyMs;
        recordDecision(result, ip, playerName, latencyMs);
        return result;
    }

    private static CheckResult outcome(boolean allowed, String reason, GeoResponse info,
                                       DecisionReason code, String detail) {
        return new CheckResult(allowed, reason, info, code, detail);
    }

    private CheckResult doCheckIpNow(String ip, String playerName, java.util.UUID uuid, boolean bypass) {
        GeoConfig current = config;
        if (bypass) {
            logger.info("Bypass granted to {} ({})", playerName, ip);
            return outcome(true, null, null, DecisionReason.BYPASS, "explicit bypass");
        }

        boolean isBedrock = uuid != null && current.floodgate.enabled
            && (zip.linuxaddict.georestrict.floodgate.FloodgateHandler.isBedrockPlayer(uuid)
                || zip.linuxaddict.georestrict.floodgate.GeyserHandler.isBedrockPlayer(uuid));
        if (isBedrock && current.floodgate.bypassGeorestrict) {
            logger.info("Floodgate Bedrock bypass granted to {} ({})", playerName, ip);
            return outcome(true, null, null, DecisionReason.BYPASS, "Bedrock/Floodgate bypass");
        }

        boolean localCountryBlocked = current.countryMode == GeoConfig.RestrictionMode.BLOCKLIST
            && current.countries.contains("LOCAL");
        if ((current.blockLocalConnections || localCountryBlocked) && NetworkUtils.isLocalIp(ip)) {
            logger.info("Blocked local connection from {} ({})", playerName, ip);
            GeoResponse local = new GeoResponse();
            local.ip = ip;
            local.countryCode = "LOCAL";
            local.countryName = "Local Network";
            local.provider = "local";
            String template = current.blockLocalConnections
                ? current.kickMessageLocalConnection : current.kickMessageCountry;
            CheckResult result = outcome(false, applyPlaceholders(template, local, playerName), local,
                DecisionReason.LOCAL_BLOCKED, "loopback/LAN/link-local address");
            logResultToDiscord(local, result, playerName, uuid);
            return result;
        }

        if (current.blockOwnHostConnections && isOwnHostConnection(ip, current)) {
            logger.info("Blocked own-host connection from {} ({})", playerName, ip);
            GeoResponse ownHost = new GeoResponse();
            ownHost.ip = ip;
            ownHost.provider = "own-host";
            CheckResult result = outcome(false,
                applyPlaceholders(current.kickMessageOwnHostConnection, ownHost, playerName), ownHost,
                DecisionReason.OWN_HOST_BLOCKED, "source matches this host (ownHostIps/interface IP)");
            logResultToDiscord(ownHost, result, playerName, uuid);
            return result;
        }

        if (!NetworkUtils.isValidPublicIp(ip)) {
            return outcome(true, null, null, DecisionReason.ALLOWED,
                "non-public or invalid address skipped");
        }

        GeoResponse cached = cache.get(ip, current.cacheTtlDays);
        if (cached != null) {
            CheckResult result = evaluate(cached, isBedrock, playerName);
            result.fromCache = true;
            logResultToDiscord(cached, result, playerName, uuid);
            return result;
        }

        GeoResponse response = fetchFromGateway(ip);
        if (response == null) {
            logger.warn("Lookup failed for {} ({})", playerName, ip);
            return lookupFailureResult(current, playerName);
        }

        cache.put(ip, response, current.maxCacheEntries);
        CheckResult result = evaluate(response, isBedrock, playerName);
        logResultToDiscord(response, result, playerName, uuid);
        return result;
    }

    private CheckResult lookupFailureResult(GeoConfig current, String playerName) {
        if (current.blockOnLookupFailure) {
            return outcome(false, applyPlaceholders(current.kickMessageLookupFailure, null, playerName),
                null, DecisionReason.LOOKUP_FAILED, "no provider returned a result");
        }
        return outcome(true, null, null, DecisionReason.ALLOWED,
            "lookup failed; allowed by blockOnLookupFailure=false");
    }

    public static String applyPlaceholders(String template, GeoResponse info, String playerName) {
        if (template == null) return null;
        return template
            .replace("%player%", nullSafe(playerName, "Unknown"))
            .replace("%ip%", info == null ? "Unknown" : nullSafe(info.ip, "Unknown"))
            .replace("%country%", info == null ? "Unknown" : nullSafe(info.countryCode, "Unknown"))
            .replace("%countryName%", info == null ? "Unknown" : nullSafe(info.countryName, "Unknown"))
            .replace("%asn%", info == null ? "Unknown" : nullSafe(info.asn, "Unknown"))
            .replace("%isp%", info == null ? "Unknown" : nullSafe(info.asName, "Unknown"));
    }

    private GeoResponse fetchFromGateway(String ip) {
        GeoConfig current = config;
        HttpURLConnection conn = null;
        try {
            String url = buildLookupUrl(current.gatewayUrl, ip);
            conn = openConnection(url, "GET", current);
            if (!current.gatewayToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + current.gatewayToken);
                conn.setRequestProperty("X-GeoRestrict-Token", current.gatewayToken);
            }
            int code = conn.getResponseCode();
            if (code != 200) {
                gatewayErrors.incrementAndGet();
                closeQuietly(conn.getErrorStream());
                logger.warn("Gateway HTTP {} for {}", code, ip);
                return null;
            }
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                JsonElement el = JsonParser.parseReader(r);
                if (!el.isJsonObject()) {
                    gatewayErrors.incrementAndGet();
                    return null;
                }
                JsonObject json = el.getAsJsonObject();
                if (json.has("error") && !json.get("error").isJsonNull()) {
                    gatewayErrors.incrementAndGet();
                    logger.warn("Gateway error for {}: {}", ip, json.get("error").getAsString());
                    return null;
                }
                GeoResponse response = gson.fromJson(json, GeoResponse.class);
                normalizeResponse(response, ip);
                if (response == null || isBlank(response.countryCode)) {
                    gatewayErrors.incrementAndGet();
                    logger.warn("Gateway returned incomplete data for {}", ip);
                    return null;
                }
                return response;
            }
        } catch (SocketTimeoutException e) {
            gatewayTimeouts.incrementAndGet();
            logger.warn("Gateway timeout for {} ({}ms): {}", ip, current.connectionTimeoutMs, e.getMessage());
            return null;
        } catch (IOException e) {
            gatewayErrors.incrementAndGet();
            logger.warn("Gateway I/O error for {}: {}", ip, e.getMessage());
            return null;
        } catch (Exception e) {
            gatewayErrors.incrementAndGet();
            logger.warn("Gateway request failed for {}: {}", ip, e.getMessage());
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private CheckResult evaluate(GeoResponse info, boolean isBedrock, String playerName) {
        GeoConfig current = config;
        if (info == null) return outcome(true, null, null, DecisionReason.ALLOWED, null);

        if (current.countryMode != GeoConfig.RestrictionMode.DISABLED) {
            String country = normalizeCode(info.countryCode);
            boolean listed = current.countries.contains(country);
            if (current.countryMode == GeoConfig.RestrictionMode.ALLOWLIST && !listed) {
                logger.info("Blocked {} (country {} not allowlisted)", info.ip, country);
                return outcome(false, applyPlaceholders(current.kickMessageCountry, info, playerName), info,
                    DecisionReason.COUNTRY_NOT_ALLOWLISTED, "country " + country + " not in allowlist");
            }
            if (current.countryMode == GeoConfig.RestrictionMode.BLOCKLIST && listed) {
                logger.info("Blocked {} (country {} on blocklist)", info.ip, country);
                return outcome(false, applyPlaceholders(current.kickMessageCountry, info, playerName), info,
                    DecisionReason.COUNTRY_BLOCKED, "country " + country + " on blocklist");
            }
        }

        if (current.asnMode != GeoConfig.RestrictionMode.DISABLED && !current.asns.isEmpty()) {
            String asn = normalizeCode(info.asn);
            boolean listed = current.asns.contains(asn);
            if (current.asnMode == GeoConfig.RestrictionMode.ALLOWLIST && !listed) {
                logger.info("Blocked {} (ASN {} not allowlisted)", info.ip, asn);
                return outcome(false, applyPlaceholders(current.kickMessageAsn, info, playerName), info,
                    DecisionReason.ASN_NOT_ALLOWLISTED, "ASN " + asn + " not in allowlist");
            }
            if (current.asnMode == GeoConfig.RestrictionMode.BLOCKLIST && listed) {
                logger.info("Blocked {} (ASN {} on blocklist)", info.ip, asn);
                return outcome(false, applyPlaceholders(current.kickMessageAsn, info, playerName), info,
                    DecisionReason.ASN_BLOCKED, "ASN " + asn + " on blocklist");
            }
        }

        if (current.vpnCheckEnabled && !(isBedrock && current.floodgate.bypassVpnCheck) && isVpn(info)) {
            logger.info("Blocked {} (vpn/hosting/proxy/keyword)", info.ip);
            String keyword = matchedVpnKeyword(info);
            String detail = keyword != null
                ? "vpnKeyword \"" + keyword + "\" matched AS name \"" + nullSafe(info.asName, "Unknown") + "\""
                : "provider flags: " + vpnFlagDetail(info);
            return outcome(false, applyPlaceholders(current.kickMessageVpn, info, playerName), info,
                DecisionReason.VPN_FLAGGED, detail);
        }

        return outcome(true, null, info, DecisionReason.ALLOWED, null);
    }

    public boolean isVpn(GeoResponse info) {
        if (info == null) return false;
        if (info.isVpn || info.isHosting || info.isProxy) return true;
        return matchedVpnKeyword(info) != null;
    }

    public String matchedVpnKeyword(GeoResponse info) {
        if (info == null || info.asName == null) return null;
        String asName = info.asName.toLowerCase(Locale.ROOT);
        for (String badWord : config.vpnKeywords) {
            if (asName.contains(badWord.toLowerCase(Locale.ROOT))) {
                return badWord;
            }
        }
        return null;
    }

    private static String vpnFlagDetail(GeoResponse info) {
        java.util.List<String> flags = new java.util.ArrayList<>();
        if (info.isVpn) flags.add("VPN");
        if (info.isHosting) flags.add("hosting");
        if (info.isProxy) flags.add("proxy");
        if (info.isMobile) flags.add("mobile");
        return flags.isEmpty() ? "keyword match" : String.join(", ", flags);
    }

    private HttpURLConnection openConnection(String urlString, String method, GeoConfig current) throws Exception {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(current.connectionTimeoutMs);
        conn.setReadTimeout(current.connectionTimeoutMs);
        conn.setRequestProperty("User-Agent", PluginInfo.USER_AGENT);
        conn.setRequestProperty("Accept", "application/json");
        return conn;
    }

    private int postJson(String urlString, String body, GeoConfig current) {
        HttpURLConnection conn = null;
        try {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            conn = openConnection(urlString, "POST", current);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }
            int code = conn.getResponseCode();
            closeQuietly(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            return code;
        } catch (Exception e) {
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String buildLookupUrl(String baseUrl, String ip) {
        String trimmed = isBlank(baseUrl) ? GeoConfigConstants.DEFAULT_GATEWAY_URL : baseUrl.trim();
        String separator = trimmed.contains("?")
            ? (trimmed.endsWith("?") || trimmed.endsWith("&") ? "" : "&")
            : "?";
        return trimmed + separator + "ip=" + URLEncoder.encode(ip, StandardCharsets.UTF_8);
    }

    private void normalizeResponse(GeoResponse r, String requestedIp) {
        if (r == null) return;
        if (isBlank(r.ip)) r.ip = requestedIp;
        r.countryCode = normalizeCode(r.countryCode);
        r.asn = normalizeCode(r.asn);
    }

    private String normalizeCode(String v) {
        return v == null ? "" : v.trim().toUpperCase(Locale.ROOT);
    }

    private void logResultToDiscord(GeoResponse info, CheckResult result, String playerName, java.util.UUID uuid) {
        GeoConfig current = config;
        if (result.allowed && !current.discord.logAllowed) return;
        if (!result.allowed && !current.discord.logDenied) return;
        logToDiscord(info, result.allowed ? "Allowed" : "Blocked",
            result.allowed ? "Connection allowed." : result.reason, playerName, uuid);
    }

    private JsonObject buildDiscordPayload(GeoConfig current, GeoResponse info, String status,
                                           String reason, String playerName, java.util.UUID uuid) {
        String ip = current.discord.maskIp ? maskIp(info.ip) : info.ip;
        zip.linuxaddict.georestrict.floodgate.FloodgateHandler.BedrockPlayerInfo bedrock =
            zip.linuxaddict.georestrict.floodgate.FloodgateHandler.getBedrockInfo(uuid);
        if (bedrock == null) bedrock = zip.linuxaddict.georestrict.floodgate.GeyserHandler.getBedrockInfo(uuid);
        String xuid = bedrock != null ? bedrock.xuid : "N/A";
        String deviceOs = bedrock != null ? bedrock.deviceOs : "N/A";

        JsonArray fieldsArray = new JsonArray();
        for (GeoConfig.EmbedField f : current.discord.fields) {
            String value = f.value
                .replace("%player%", nullSafe(playerName, "Unknown"))
                .replace("%status%", status)
                .replace("%ip%", nullSafe(ip, "Unknown"))
                .replace("%country%", nullSafe(info.countryCode, "Unknown"))
                .replace("%asn%", nullSafe(info.asn, "Unknown"))
                .replace("%isp%", nullSafe(info.asName, "Unknown"))
                .replace("%xuid%", nullSafe(xuid, "N/A"))
                .replace("%device_os%", nullSafe(deviceOs, "N/A"))
                .replace("%reason%", reason == null ? "" : reason);

            JsonObject obj = new JsonObject();
            obj.addProperty("name", f.name);
            obj.addProperty("value", value);
            obj.addProperty("inline", f.inline);
            fieldsArray.add(obj);
        }

        JsonObject embed = new JsonObject();
        embed.addProperty("title", current.discord.title);
        embed.addProperty("color",
            "Allowed".equals(status) ? current.discord.colorAllowed : current.discord.colorDenied);
        embed.add("fields", fieldsArray);

        JsonArray embeds = new JsonArray();
        embeds.add(embed);

        JsonObject payload = new JsonObject();
        payload.add("embeds", embeds);
        return payload;
    }

    private int sendDiscordPayload(GeoConfig current, String body) {
        int code = postJson(current.discord.webhook, body, current);
        boolean retry = code == -1 || code == 408 || code == 429 || code >= 500;
        if (retry) code = postJson(current.discord.webhook, body, current);
        if (code < 200 || code >= 300) {
            logger.warn("Discord webhook returned HTTP {}{}", code, retry ? " after retry" : "");
        }
        return code;
    }

    private void logToDiscord(GeoResponse info, String status, String reason, String playerName, java.util.UUID uuid) {
        GeoConfig current = config;
        if (isBlank(current.discord.webhook)) return;

        discordExecutor.execute(() -> {
            try {
                String body = gson.toJson(buildDiscordPayload(current, info, status, reason, playerName, uuid));
                sendDiscordPayload(current, body);
            } catch (Exception e) {
                logger.warn("Discord webhook delivery failed: {}", e.getMessage());
            }
        });
    }

    public CompletableFuture<Integer> testDiscordWebhook() {
        GeoConfig current = config;
        if (current == null || current.discord == null || isBlank(current.discord.webhook)) {
            return CompletableFuture.completedFuture(-1);
        }
        GeoResponse sample = new GeoResponse();
        sample.ip = "203.0.113" + ".10";
        sample.countryCode = "US";
        sample.countryName = "United States";
        sample.asn = "AS64500";
        sample.asName = "Example ISP";
        sample.provider = "test";
        String body = gson.toJson(buildDiscordPayload(current, sample, "Allowed",
            "Test message from /georestrict testdiscord", "GeoRestrictTest", null));
        return CompletableFuture.supplyAsync(() -> sendDiscordPayload(current, body), discordExecutor);
    }

    private void closeQuietly(InputStream s) {
        if (s == null) return;
        try { s.close(); } catch (Exception ignored) {}
    }

    private String maskIp(String ip) {
        if (ip == null) return "Unknown";
        if (ip.contains(".") && ip.split("\\.").length == 4) {
            String[] p = ip.split("\\.");
            return p[0] + "." + p[1] + ".x.x";
        }
        if (ip.contains(":")) {
            return ip.length() <= 9 ? ip + "..." : ip.substring(0, 9) + "...";
        }
        return "Masked";
    }

    private static String nullSafe(String v, String fallback) {
        return (v == null || v.isEmpty()) ? fallback : v;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static class LookupThreadFactory implements ThreadFactory {
        private final AtomicInteger counter = new AtomicInteger(1);
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "GeoRestrict-Lookup-" + counter.getAndIncrement());
            t.setDaemon(true);
            return t;
        }
    }

    public static class CheckResult {
        public final boolean allowed;
        public final String reason;
        public final GeoResponse info;
        public DecisionReason reasonCode = DecisionReason.UNKNOWN;
        public String detail;
        public boolean fromCache;
        public long latencyMs;

        public CheckResult(boolean allowed, String reason, GeoResponse info) {
            this.allowed = allowed;
            this.reason = reason;
            this.info = info;
        }

        public CheckResult(boolean allowed, String reason, GeoResponse info,
                           DecisionReason reasonCode, String detail) {
            this.allowed = allowed;
            this.reason = reason;
            this.info = info;
            this.reasonCode = reasonCode == null ? DecisionReason.UNKNOWN : reasonCode;
            this.detail = detail;
        }
    }
}
