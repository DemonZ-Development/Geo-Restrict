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

import java.io.File;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

public final class CommandHandler {

    public interface Sender {
        boolean hasPermission(String permission);
        void sendMessage(String legacyMessage);
    }

    public interface IpResolver {
        String resolveOnlinePlayerIp(String playerName);
    }

    private final GeoRestrictService service;
    private final GeoCache cache;
    private final File configFile;
    private final BiConsumer<GeoConfig, Runnable> configReloader;

    public CommandHandler(GeoRestrictService service,
                          GeoCache cache,
                          File configFile,
                          BiConsumer<GeoConfig, Runnable> configReloader) {
        this.service = service;
        this.cache = cache;
        this.configFile = configFile;
        this.configReloader = configReloader;
    }

    public boolean execute(Sender sender, IpResolver resolver, String[] args) {
        if (!sender.hasPermission("georestrict.admin")) {
            sender.sendMessage(legacy("&cYou do not have permission to use this command."));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(legacy("&b&lGeoRestrict &7v" + PluginInfo.VERSION));
            sender.sendMessage(legacy("&7By &bDemonz Development"));
            sender.sendMessage(legacy("&7https://demonz.org/"));
            sender.sendMessage(legacy("&7Type &f/georestrict help&7 for commands, &f/georestrict setup&7 for a simple setup checklist."));
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "check":
                handleCheck(sender, resolver, args);
                break;
            case "purgecache":
                cache.purgeAll();
                sender.sendMessage(legacy("&aGeoRestrict cache purged successfully."));
                break;
            case "cachestats":
                handleCacheStats(sender);
                break;
            case "reload":
                reloadConfig(sender);
                break;
            case "stats":
                handleStats(sender, args);
                break;
            case "recent":
                handleRecent(sender, args);
                break;
            case "validate":
                handleValidate(sender);
                break;
            case "testdiscord":
                handleTestDiscord(sender);
                break;
            case "setup":
                handleSetup(sender);
                break;
            case "help":
                handleHelp(sender);
                break;
            default:
                sender.sendMessage(legacy("&cUsage: /georestrict <check|stats|recent|validate|testdiscord|setup|help|purgecache|cachestats|reload>"));
                break;
        }
        return true;
    }

    private void handleCheck(Sender sender, IpResolver resolver, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(legacy("&cUsage: /georestrict check <ip|player>"));
            return;
        }

        String target = args[1];
        String ip = resolver.resolveOnlinePlayerIp(target);
        final String ipToCheck = (ip == null || ip.isEmpty()) ? target : ip;

        sender.sendMessage(legacy("&7Checking IP: " + ipToCheck + "..."));
        service.checkIp(ipToCheck, target).whenComplete((result, error) -> {
            if (error != null) {
                sender.sendMessage(legacy("&cLookup failed: " + error.getMessage()));
                return;
            }
            sender.sendMessage(legacy("&7Result for " + ipToCheck + ":"));
            sender.sendMessage(legacy("&7Allowed: " + (result.allowed ? "&aYes" : "&cNo")));
            DecisionReason code = result.reasonCode == null ? DecisionReason.UNKNOWN : result.reasonCode;
            sender.sendMessage(legacy("&7Why: &f" + code.label()
                + (result.detail == null || result.detail.isEmpty() ? "" : " &7(" + result.detail + ")")));
            if (!result.allowed && result.reason != null) {
                sender.sendMessage(legacy("&7Kick message: &f" + result.reason));
            }
            if (result.info != null) {
                String country = nullSafe(result.info.countryCode);
                if (result.info.countryName != null && !result.info.countryName.isEmpty()) {
                    country += " (" + result.info.countryName + ")";
                }
                sender.sendMessage(legacy("&7Country: " + country));
                sender.sendMessage(legacy("&7ASN: " + nullSafe(result.info.asn)));
                sender.sendMessage(legacy("&7ISP: " + nullSafe(result.info.asName)));
                sender.sendMessage(legacy("&7Flags: &f" + flagSummary(result.info)));
                String source = result.fromCache ? "cache"
                    : "gateway" + (result.info.provider == null || result.info.provider.isEmpty()
                        ? "" : " (" + result.info.provider + ")");
                sender.sendMessage(legacy("&7Source: &f" + source));
            }
            if (result.latencyMs > 0) {
                sender.sendMessage(legacy("&7Latency: &f" + result.latencyMs + " ms"));
            }
        });
    }

    private void handleCacheStats(Sender sender) {
        GeoCache.CacheStats stats = cache.getStats();
        sender.sendMessage(legacy("&b&lGeoRestrict Cache Stats"));
        sender.sendMessage(legacy("&7Entries: &f" + stats.entryCount));
        sender.sendMessage(legacy("&7File size: &f" + String.format(Locale.ROOT, "%.2f", stats.fileSizeBytes / 1024.0) + " KB"));
        sender.sendMessage(legacy("&7Cache lookups: &f" + stats.hits + " hits / " + stats.misses + " misses ("
            + String.format(Locale.ROOT, "%.1f", stats.hitRatePercent()) + "% hits)"));
        if (stats.oldestEntryTimestamp > 0) {
            long ageMs = System.currentTimeMillis() - stats.oldestEntryTimestamp;
            long ageDays = ageMs / 1000L / 60 / 60 / 24;
            long ageHours = ageMs / 1000L / 60 / 60 % 24;
            sender.sendMessage(legacy("&7Oldest entry: &f" + ageDays + "d " + ageHours + "h ago"));
        } else {
            sender.sendMessage(legacy("&7Oldest entry: &fN/A"));
        }
    }

    private void reloadConfig(Sender sender) {
        ConfigLoader.LoadResult loaded = ConfigLoader.tryLoad(configFile);
        if (!loaded.parseOk) {
            sender.sendMessage(legacy("&cReload refused: config.yml has errors (" + loaded.error + ")."));
            sender.sendMessage(legacy("&cYour previous settings are still active. Fix the file, then run /georestrict validate."));
            return;
        }
        for (String warning : loaded.warnings) {
            sender.sendMessage(legacy("&eWarning: " + warning));
        }
        configReloader.accept(loaded.config, () -> sender.sendMessage(legacy("&aGeoRestrict config reloaded.")));
    }

    private void handleStats(Sender sender, String[] args) {
        if (args.length > 1 && args[1].equalsIgnoreCase("reset")) {
            service.resetStats();
            sender.sendMessage(legacy("&aGeoRestrict stats reset."));
            return;
        }
        GeoStats stats = service.getStats();
        long uptimeSeconds = Math.max(0, (System.currentTimeMillis() - stats.startedAtMillis) / 1000L);
        sender.sendMessage(legacy("&b&lGeoRestrict Stats &7(since startup, " + formatDuration(uptimeSeconds) + ")"));
        sender.sendMessage(legacy("&7Checks: &f" + stats.checks
            + "  &7Allowed: &a" + stats.allowed + "  &7Blocked: &c" + (stats.checks - stats.allowed)));
        for (DecisionReason reason : DecisionReason.values()) {
            if (reason == DecisionReason.ALLOWED) continue;
            long count = stats.blockedBy(reason);
            if (count > 0) {
                sender.sendMessage(legacy("&7  " + reason.label() + ": &f" + count));
            }
        }
        sender.sendMessage(legacy("&7Cache: &f" + stats.cacheHits + " hits / " + stats.cacheMisses
            + " misses (" + String.format(Locale.ROOT, "%.1f", stats.cacheHitRatePercent()) + "% hits)"));
        sender.sendMessage(legacy("&7Gateway: &f" + stats.gatewayErrors + " errors, "
            + stats.gatewayTimeouts + " timeouts"));
        sender.sendMessage(legacy("&7Latency: &flast " + stats.lastLatencyMs
            + " ms, average " + stats.averageLatencyMs + " ms"));
        sender.sendMessage(legacy("&7Tip: &f/georestrict stats reset&7 zeroes these counters."));
    }

    private void handleRecent(Sender sender, String[] args) {
        int limit = 10;
        if (args.length > 1) {
            try {
                limit = Math.max(1, Math.min(50, Integer.parseInt(args[1])));
            } catch (NumberFormatException ignored) {
                sender.sendMessage(legacy("&cUsage: /georestrict recent [1-50]"));
                return;
            }
        }
        List<DecisionLog.RecentDecision> recent = service.getDecisionLog().recent(limit);
        if (recent.isEmpty()) {
            sender.sendMessage(legacy("&7No decisions recorded yet. Joins and /georestrict check calls will appear here."));
            return;
        }
        DateTimeFormatter time = DateTimeFormatter.ofPattern("HH:mm:ss");
        sender.sendMessage(legacy("&b&lRecent GeoRestrict decisions"));
        for (DecisionLog.RecentDecision d : recent) {
            String at = LocalTime.ofInstant(Instant.ofEpochMilli(d.timestampMillis), ZoneId.systemDefault()).format(time);
            String verdict = d.allowed ? "&aAllowed" : "&cBlocked";
            String where = nullSafe(d.countryCode) + "/" + nullSafe(d.asn);
            sender.sendMessage(legacy("&7" + at + " &f" + nullSafe(d.playerName)
                + "&7 " + d.ip + " " + verdict + "&7 " + d.reason.label() + " &7(" + where + ")"));
        }
    }

    private void handleValidate(Sender sender) {
        ConfigLoader.LoadResult loaded = ConfigLoader.tryLoad(configFile);
        if (!loaded.parseOk) {
            sender.sendMessage(legacy("&cConfig file has errors: " + loaded.error));
            sender.sendMessage(legacy("&7Fix config.yml and try again. Nothing was changed."));
        } else {
            sender.sendMessage(legacy("&aConfig file parses OK."));
            for (String warning : loaded.warnings) {
                sender.sendMessage(legacy("&eWarning: " + warning));
            }
            if (loaded.warnings.isEmpty()) {
                sender.sendMessage(legacy("&7No problems found."));
            }
        }
        GeoConfig current = service.getConfig();
        sender.sendMessage(legacy("&7Active now: &fcountry " + current.countryMode + " (" + sizeOf(current.countries)
            + "), ASN " + current.asnMode + " (" + sizeOf(current.asns) + "), VPN check "
            + (current.vpnCheckEnabled ? "on" : "off") + ", local blocking "
            + (current.blockLocalConnections ? "on" : "off") + ", own-host blocking "
            + (current.blockOwnHostConnections ? "on" : "off")));
    }

    private void handleTestDiscord(Sender sender) {
        GeoConfig current = service.getConfig();
        if (current.discord == null || current.discord.webhook == null || current.discord.webhook.isBlank()) {
            sender.sendMessage(legacy("&cNo Discord webhook configured. Set discord.webhook in config.yml first."));
            return;
        }
        sender.sendMessage(legacy("&7Sending a test embed to Discord..."));
        service.testDiscordWebhook().whenComplete((code, error) -> {
            if (error != null) {
                sender.sendMessage(legacy("&cDiscord test failed: " + error.getMessage()));
            } else if (code >= 200 && code < 300) {
                sender.sendMessage(legacy("&aDiscord test delivered (HTTP " + code + "). Check your Discord channel."));
            } else {
                sender.sendMessage(legacy("&cDiscord returned HTTP " + code + ". Check the webhook URL in config.yml."));
            }
        });
    }

    private void handleHelp(Sender sender) {
        sender.sendMessage(legacy("&b&lGeoRestrict commands &7(v" + PluginInfo.VERSION + ")"));
        sender.sendMessage(legacy("&f/georestrict check <ip|player>&7 — why would this connection be allowed/blocked?"));
        sender.sendMessage(legacy("&f/georestrict stats&7 — allowed/blocked counts, cache and gateway health (stats reset to zero)"));
        sender.sendMessage(legacy("&f/georestrict recent [n]&7 — the last allow/block decisions"));
        sender.sendMessage(legacy("&f/georestrict validate&7 — check config.yml for typos without applying"));
        sender.sendMessage(legacy("&f/georestrict setup&7 — simple step-by-step setup checklist"));
        sender.sendMessage(legacy("&f/georestrict testdiscord&7 — send a test Discord alert"));
        sender.sendMessage(legacy("&f/georestrict cachestats&7 — cache size and hit rate"));
        sender.sendMessage(legacy("&f/georestrict purgecache&7 — clear cached lookups"));
        sender.sendMessage(legacy("&f/georestrict reload&7 — safely re-read config.yml"));
        sender.sendMessage(legacy("&7Guide: &f" + PluginInfo.DOCS_URL + "configuration"));
    }

    private void handleSetup(Sender sender) {
        GeoConfig c = service.getConfig();
        sender.sendMessage(legacy("&b&lGeoRestrict simple setup"));
        sender.sendMessage(legacy("&71. Country rules: &f" + c.countryMode + " " + joinLimited(c.countries, 8)
            + "&7 — edit countryMode/countries in config.yml"));
        sender.sendMessage(legacy("&72. ASN rules: &f" + c.asnMode + " " + joinLimited(c.asns, 8)
            + "&7 (optional network blocking)"));
        sender.sendMessage(legacy("&73. VPN/proxy check: &f" + (c.vpnCheckEnabled ? "on" : "off")
            + "&7 (" + sizeOf(c.vpnKeywords) + " keywords)"));
        sender.sendMessage(legacy("&74. Local connections: &f" + (c.blockLocalConnections
            ? "blocked (only enable on the public-facing server/proxy)"
            : "allowed (solo/LAN servers usually keep this off)")
            + "&7; same-host connections: &f" + (c.blockOwnHostConnections ? "blocked" : "allowed")));
        boolean discordSet = c.discord != null && c.discord.webhook != null && !c.discord.webhook.isBlank();
        sender.sendMessage(legacy("&75. Discord alerts: &f" + (discordSet
            ? "webhook set — run /georestrict testdiscord to verify"
            : "not set — paste a webhook URL into discord.webhook for join alerts")));
        boolean defaultGateway = GeoConfigConstants.DEFAULT_GATEWAY_URL.equals(c.gatewayUrl);
        sender.sendMessage(legacy("&76. Lookup gateway: &f" + (defaultGateway
            ? "default public Worker (recommended — leave as-is)"
            : "custom gatewayUrl set")));
        sender.sendMessage(legacy("&77. If lookups fail: &f" + (c.blockOnLookupFailure
            ? "players are blocked until the gateway is back"
            : "players are let in (server stays reachable during outages)")));
        sender.sendMessage(legacy("&8Then: /georestrict validate, /georestrict testdiscord, /georestrict check <ip>"));
        sender.sendMessage(legacy("&8Full guide: &f" + PluginInfo.DOCS_URL + "configuration"));
    }

    private static String flagSummary(GeoResponse info) {
        List<String> flags = new java.util.ArrayList<>();
        if (info.isVpn) flags.add("VPN");
        if (info.isHosting) flags.add("hosting");
        if (info.isProxy) flags.add("proxy");
        if (info.isMobile) flags.add("mobile");
        return flags.isEmpty() ? "none" : String.join(", ", flags);
    }

    private static String joinLimited(List<String> values, int max) {
        if (values == null || values.isEmpty()) return "[]";
        if (values.size() <= max) return values.toString();
        return values.subList(0, max) + " (+" + (values.size() - max) + " more)";
    }

    private static int sizeOf(List<String> values) {
        return values == null ? 0 : values.size();
    }

    private static String formatDuration(long totalSeconds) {
        long hours = totalSeconds / 3600;
        long minutes = totalSeconds % 3600 / 60;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + (totalSeconds % 60) + "s";
        return totalSeconds + "s";
    }

    private static String nullSafe(String s) {
        return s == null || s.isEmpty() ? "Unknown" : s;
    }

    public static String legacy(String s) {
        return s.replace('&', '\u00A7');
    }
}
