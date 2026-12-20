[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220b)](https://demonz.org)
# GeoRestrict

GeoRestrict is a geographic access control plugin for Paper, Folia, and Velocity networks. It checks connecting IPs against country, ASN, VPN or proxy flags, and local network rules stored in `config.yml`, with no required dependencies and no remote panel.

It is:

* **built for edge or backend** - install once on Velocity where real player addresses land, or on Paper and Folia backends without separate builds.
* **local-first** - caches normalized lookups on disk (30-day TTL, 100,000-entry default cap) using debounced atomic saves and scheduled expiry cleanup.
* **clear during outages** - blocks uncached joins when lookups fail (`blockOnLookupFailure: true`); switch to `false` to keep the server open during gateway downtime.
* **single universal jar** - targets Java 17 bytecode and runs on Paper, Folia, Purpur, Spigot, Bukkit, Velocity, BungeeCord, and Waterfall (use the newer Java runtime required by your server version).
* **extensible** - provides `GeoRestrictAPI.lookup(ip)` for plugins that want country, ASN, and hosting lookups without kicking players.
* **free and open source** - licensed under GPL-3.0-or-later with full source code on GitHub.

### Also Included

* **Local and host checks** - `blockLocalConnections` and `blockOwnHostConnections` default to `false` so local testing stays safe until you turn them on.
* **Bedrock and bypass controls** - optional Geyser and Floodgate hooks (`floodgate.enabled: true`, `bypassGeorestrict: false`, `bypassVpnCheck: false`), plus `georestrict.bypass` (default `false`) on Bukkit-compatible servers.
* **Discord webhook alerts** - off by default (`discord.webhook: ""`). When set, denied joins send asynchronously with IP masking enabled (`maskIp: true`) and allowed joins disabled (`logAllowed: false`).
* **Out-of-the-box defaults** - country `BLOCKLIST` (`CN`, `RU`, `KP`, `IR`), `asnMode: DISABLED`, `vpnCheckEnabled: true`, `updateCheck: true` (`updateSource: auto`), and seasonal console/admin-join notices (`events.enabled: true`).
* **Privacy & metrics** - cache misses send the player's IP to your configured `gatewayUrl`; aggregate bStats metrics cover [Bukkit](https://bstats.org/plugin/bukkit/georestrict/32871), [BungeeCord](https://bstats.org/plugin/bungeecord/georestrict/32872), and [Velocity](https://bstats.org/plugin/velocity/georestrict/32873).

For full command tables, permissions, and config keys, see the [Commands Guide](https://georestrict-docs.pages.dev/commands) and [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Drop `georestrict-2.2.0.jar` into `plugins/`.
2. Restart once to generate `plugins/GeoRestrict/config.yml`.
3. Edit `countryMode`, `countries`, and optional ASN, VPN, or local rules.
4. Run `/georestrict reload`, then confirm behavior with `/georestrict check <ip|player>`.

### Useful Links
For the latest jars and quick updates, head to [demonz.org](https://demonz.org).

Full setup guides, commands, permissions, and API docs live on the [wiki](https://georestrict-docs.pages.dev/). Check the [Privacy Policy](https://georestrict-docs.pages.dev/privacy) and [Terms](https://georestrict-docs.pages.dev/terms) before pointing traffic at the default lookup gateway.

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [open an issue on GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues).
