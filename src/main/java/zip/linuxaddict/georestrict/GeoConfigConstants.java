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

import java.util.Arrays;
import java.util.List;

public final class GeoConfigConstants {

    public static final int CURRENT_VERSION = 7;
    public static final String DEFAULT_GATEWAY_URL = "https://geoprotect.demonzdevelopment-e64.workers.dev/";

    public static final List<String> DEFAULT_VPN_KEYWORDS = Arrays.asList(
        "vpn", "virtual private network",
        "proxy", "proxies", "proxy server",
        "tor ", "tor exit", "exit node",
        "shadowsocks", "wireguard", "openvpn", "ipsec", "softether",
        "socks", "socks5",
        "anonymizer", "anonymouse", "anonymous proxy", "anonymous vpn",
        "nordvpn", "expressvpn", "surfshark", "protonvpn", "proton vpn",
        "mullvad", "private internet access", "privateinternetaccess",
        "pia network", "cyberghost", "windscribe", "ipvanish", "vyprvpn",
        "hotspot shield", "tunnelbear", "zenmate", "hide.me", "perfect privacy",
        "airvpn", "ivpn", "trust.zone", "purevpn", "safervpn", "astrill",
        "goose vpn", "hidemyass", "cryptostorm", "vpngate",
        "amazon aws", "amazon web services", "google cloud", "google cloud platform",
        "microsoft azure", "digitalocean", "linode", "vultr", "hetzner",
        "ovh sas", "scaleway", "contabo", "hostinger", "godaddy", "namecheap",
        "bluehost", "dreamhost", "hostgator", "ionos", "liquidweb", "interserver",
        "a2hosting", "siteground", "inmotion", "nexcess", "wpengine", "kinsta",
        "kamatera", "phoenixnap", "cherry servers", "frantech", "incognet",
        "psychz networks", "psychz", "buyvm", "choopa", "ramnode", "serverhub",
        "datacamp", "tzulo", "leaseweb", "m247", "proton", "datacenter",
        "quadranet", "rackspace", "cloudflare", "fastly", "akamai",
        "google llc", "amazon.com", "microsoft corp"
    );

    public static final String DEFAULT_CONFIG_YAML =
        "# ============================================\n" +
        "#        GeoRestrict Configuration\n" +
        "#     (c) Demonz Development 2026\n" +
        "#   https://demonz.org/\n" +
        "# ============================================\n" +
        "# Help and full configuration guide:\n" +
        "#   " + PluginInfo.DOCS_URL + "configuration\n" +
        "# Report a problem or share feedback:\n" +
        "#   " + PluginInfo.SUPPORT_URL + "\n" +
        "#\n" +
        "# IMPORTANT: Unless you operate your own lookup infrastructure, do not\n" +
        "# change gatewayUrl, gatewayToken, or anything\n" +
        "# related to the Worker. A wrong value can block every uncached join.\n" +
        "# Read the configuration guide first and ask us if you are unsure.\n" +
        "#\n" +
        "# Bump configVersion only when this file format changes.\n" +
        "configVersion: " + CURRENT_VERSION + "\n" +
        "\n" +
        "# ----- Lookup gateway -----\n" +
        "# Most servers should leave this entire section exactly as generated.\n" +
        "# The plugin sends public IPs to this Worker, which queries the\n" +
        "# configured geolocation providers. Set GATEWAY_TOKENS in the\n" +
        "# Worker to require a shared secret; mirror it in gatewayToken.\n" +
        "gatewayUrl: \"" + DEFAULT_GATEWAY_URL + "\"\n" +
        "gatewayToken: \"\"\n" +
        "# If every lookup fails, block the player. Recommended: true.\n" +
        "blockOnLookupFailure: true\n" +
        "# Background threads for HTTP lookups and webhook delivery.\n" +
        "lookupThreads: 4\n" +
        "# Hard cap on cache size; oldest entries are dropped past this.\n" +
        "maxCacheEntries: 100000\n" +
        "\n" +
        "# ----- Local player connections -----\n" +
        "# Opt-in: block loopback, LAN, link-local and IPv6 unique-local IPs.\n" +
        "# Leave false on backends that see a local proxy/Geyser IP.\n" +
        "# Enable on the public-facing proxy, or forward real player IPs first.\n" +
        "# Public player IPs and existing bypasses keep their normal behavior.\n" +
        "blockLocalConnections: false\n" +
        "\n" +
        "# ----- Connections from this host itself -----\n" +
        "# Block players connecting from the same machine that hosts this\n" +
        "# server (e.g. a bot/client on your own machine using its public IP).\n" +
        "# Interface IPs are auto-detected; add IPs/CIDRs for NAT/public-IP\n" +
        "# cases below (single IPs or CIDR ranges like 198.51.100.0/24).\n" +
        "blockOwnHostConnections: false\n" +
        "ownHostIps: []\n" +
        "# ownHostIps:\n" +
        "#   - \"203.0.113.10\"\n" +
        "\n" +
        "# ----- Country -----\n" +
        "countryMode: BLOCKLIST    # ALLOWLIST | BLOCKLIST | DISABLED\n" +
        "countries:\n" +
        "  - CN\n" +
        "  - RU\n" +
        "  - KP\n" +
        "  - IR\n" +
        "\n" +
        "# ----- ASN / ISP -----\n" +
        "asnMode: DISABLED         # ALLOWLIST | BLOCKLIST | DISABLED\n" +
        "asns: []\n" +
        "\n" +
        "# ----- VPN / Hosting / Proxy -----\n" +
        "vpnCheckEnabled: true\n" +
        "vpnKeywords:\n" +
        keywordListAsYaml() +
        "\n" +
        "# ----- Kick messages -----\n" +
        "kickMessageCountry: \"Your country is not allowed on this server.\"\n" +
        "kickMessageAsn: \"Your ISP/ASN is not allowed on this server.\"\n" +
        "kickMessageVpn: \"VPN or proxy connections are not allowed.\"\n" +
        "kickMessageLookupFailure: \"Geo verification is temporarily unavailable. Please try again later.\"\n" +
        "kickMessageLocalConnection: \"Local network connections are not allowed on this server.\"\n" +
        "kickMessageOwnHostConnection: \"Connections from this server's own host are not allowed.\"\n" +
        "\n" +
        "# ----- Recent decisions log -----\n" +
        "# Keeps the last N allow/block decisions in memory for:\n" +
        "#   /georestrict recent\n" +
        "# Nothing is written to disk; the list clears on restart. 0 disables.\n" +
        "logging:\n" +
        "  recentDecisions: 100\n" +
        "\n" +
        "# ----- Seasonal events -----\n" +
        "# Built-in calendar: New Year (1 Jan), Valentine's Day (14 Feb),\n" +
        "# Easter Sunday, St. Patrick's Day (17 Mar), Halloween (31 Oct)\n" +
        "# and Christmas Day (25 Dec). New events are added over time.\n" +
        "# consoleCountdown: print \"Christmas in X days\" lines at startup,\n" +
        "#   starting countdownDays before the event (default 30 = one month).\n" +
        "# consoleWish: print a highlighted Demonz Development wish in the\n" +
        "#   console on the event day, as soon as the server has started.\n" +
        "# joinWish: privately wish admins in chat every time they join\n" +
        "#   on the event day. wishAdminsOnly false wishes every player.\n" +
        "events:\n" +
        "  enabled: true\n" +
        "  consoleCountdown: true\n" +
        "  consoleWish: true\n" +
        "  joinWish: true\n" +
        "  wishAdminsOnly: true\n" +
        "  countdownDays: 30\n" +
        "\n" +
        "# ----- Cache & network -----\n" +
        "cacheTtlDays: 30\n" +
        "updateCheck: true\n" +
        "# Update feed: auto (DemonZ + Modrinth, newest wins) | demonz | modrinth\n" +
        "updateSource: auto\n" +
        "connectionTimeoutMs: 3000\n" +
        "\n" +
        "# ----- Floodgate / Geyser (Bedrock) -----\n" +
        "floodgate:\n" +
        "  enabled: true\n" +
        "  bypassGeorestrict: false\n" +
        "  bypassVpnCheck: false\n" +
        "\n" +
        "# ----- Discord webhook -----\n" +
        "discord:\n" +
        "  webhook: \"\"\n" +
        "  maskIp: true\n" +
        "  logAllowed: false\n" +
        "  logDenied: true\n" +
        "  title: \"GeoRestrict\"\n" +
        "  colorAllowed: 65280\n" +
        "  colorDenied: 16711680\n" +
        "  fields:\n" +
        "    - { name: \"Player\",  value: \"%player%\",  inline: true }\n" +
        "    - { name: \"Status\",  value: \"%status%\",  inline: true }\n" +
        "    - { name: \"IP\",      value: \"%ip%\",      inline: true }\n" +
        "    - { name: \"Country\", value: \"%country%\", inline: true }\n" +
        "    - { name: \"ASN\",     value: \"%asn%\",     inline: true }\n" +
        "    - { name: \"ISP\",     value: \"%isp%\",     inline: false }\n" +
        "    - { name: \"Reason\",  value: \"%reason%\",  inline: false }\n";

    private static String keywordListAsYaml() {
        StringBuilder sb = new StringBuilder();
        for (String k : DEFAULT_VPN_KEYWORDS) {
            sb.append("  - \"").append(k).append("\"\n");
        }
        return sb.toString();
    }

    private GeoConfigConstants() {}
}
