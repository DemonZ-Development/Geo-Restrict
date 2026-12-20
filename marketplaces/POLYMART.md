[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220a)](https://demonz.org)
# GeoRestrict

GeoRestrict is a geographic access control plugin for Minecraft servers and proxies. It checks player joins by country, ASN, VPN or proxy flags, and local addresses from a plain `config.yml`, with no required dependencies and no external dashboard.

It is:

* **configurable** - run country and ASN lists in `BLOCKLIST`, `ALLOWLIST`, or `DISABLED` mode, edit VPN keywords, and write your own kick messages.
* **local-first** - caches recent answers in a bounded JSON file (30-day TTL, 100,000-entry cap) with debounced atomic writes and automatic expiry pruning.
* **predictable on outages** - blocks uncached joins when the lookup gateway fails (`blockOnLookupFailure: true`); switch to `false` to fail open during downtime.
* **one universal jar** - targets Java 17 bytecode for Bukkit, Spigot, Paper, Purpur, Folia, BungeeCord, Waterfall, and Velocity (use the newer Java runtime required by your server).
* **developer-friendly** - provides `GeoRestrictAPI.lookup(ip)` so other plugins can inspect country, ASN, and hosting flags without kicking players.
* **free and open source** - licensed under GPL-3.0-or-later with source code on GitHub.

### Also Included

* **Local and host checks** - `blockLocalConnections` and `blockOwnHostConnections` ship `false`; enable them only where real client socket addresses reach the server.
* **Bedrock and bypass support** - optional Geyser and Floodgate integration (`floodgate.enabled: true`, `bypassGeorestrict: false`, `bypassVpnCheck: false`), plus `georestrict.bypass` (default `false`) on Bukkit-compatible backends.
* **Discord alerts** - disabled by default (`discord.webhook: ""`). Denied joins post asynchronously with `maskIp: true` and `logAllowed: false`.
* **Default settings** - country `BLOCKLIST` (`CN`, `RU`, `KP`, `IR`), `asnMode: DISABLED`, `vpnCheckEnabled: true`, `updateCheck: true` (`updateSource: auto`), and seasonal console/admin-join notices (`events.enabled: true`).
* **Privacy & metrics** - cache misses send the connecting IP to your configured `gatewayUrl`; aggregate bStats metrics cover [Bukkit](https://bstats.org/plugin/bukkit/georestrict/32871), [BungeeCord](https://bstats.org/plugin/bungeecord/georestrict/32872), and [Velocity](https://bstats.org/plugin/velocity/georestrict/32873).

For full command tables, permissions, and config keys, see the [Commands Guide](https://georestrict-docs.pages.dev/commands) and [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Drop `georestrict-2.2.0.jar` into `plugins/`.
2. Restart once to generate `plugins/GeoRestrict/config.yml`.
3. Set `countryMode`, `countries`, and optional ASN or VPN rules.
4. Run `/georestrict reload`, then verify with `/georestrict check <ip>`.

### Useful Links
For the latest jars and quick updates, head to [demonz.org](https://demonz.org).

Full setup guides, commands, permissions, and API docs live on the [wiki](https://georestrict-docs.pages.dev/). Read the [Privacy Policy](https://georestrict-docs.pages.dev/privacy) and [Terms](https://georestrict-docs.pages.dev/terms) before using the default public lookup gateway.

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [open an issue on GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues).

Sponsored by [Nexeu Hosting](https://nexeu.zip/).
