[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220b)](https://demonz.org)
# GeoRestrict

GeoRestrict is a geographic access control plugin and server mod for Minecraft. It filters player joins by country, ASN, VPN or proxy flags, and local network addresses using rules stored in `config.yml`, with no required dependencies and no remote dashboard.

It is:

* **configurable** - run country and ASN lists in `BLOCKLIST`, `ALLOWLIST`, or `DISABLED` mode and edit your VPN keyword list and kick messages directly.
* **local-first** - keeps recent results in a bounded JSON cache (30-day TTL and 100,000-entry default cap) with debounced atomic writes and expiry cleanup.
* **predictable on outages** - blocks uncached joins when the lookup gateway fails (`blockOnLookupFailure: true`), or flip it to `false` to fail open.
* **cross-platform** - ships one universal Java 17 bytecode jar for Paper, Purpur, Spigot, Bukkit, Folia, Velocity, BungeeCord, and Waterfall, plus dedicated jars for Fabric, Forge, NeoForge, Sponge, and Geyser (Minecraft 1.20 through 26.4.x on Fabric/Forge/NeoForge; newer servers require newer Java runtimes).
* **developer-friendly** - exposes `GeoRestrictAPI.lookup(ip)` so other plugins and mods can read country, ASN, and hosting data without kicking players.
* **free and open source** - licensed under GPL-3.0-or-later with full source code on GitHub.

### Also Included

* **Local and host filters** - `blockLocalConnections` and `blockOwnHostConnections` both ship `false`; enable them only where real player socket addresses reach the server.
* **Bedrock and bypass support** - optional Geyser and Floodgate hooks (`floodgate.enabled: true`, `bypassGeorestrict: false`, `bypassVpnCheck: false`), plus `georestrict.bypass` (default `false`) on Bukkit-compatible backends.
* **Discord alerts** - disabled by default (`discord.webhook: ""`). When enabled, denied joins post asynchronously with IP masking on (`maskIp: true`) and allowed joins off (`logAllowed: false`).
* **Operator defaults** - country `BLOCKLIST` (`CN`, `RU`, `KP`, `IR`), `asnMode: DISABLED`, `vpnCheckEnabled: true`, `updateCheck: true` (`updateSource: auto`), and seasonal console/admin-join notices (`events.enabled: true`).
* **Privacy & metrics** - cache misses send the connecting IP to your configured gateway (`gatewayUrl`); aggregate bStats metrics run on [Bukkit](https://bstats.org/plugin/bukkit/georestrict/32871), [BungeeCord](https://bstats.org/plugin/bungeecord/georestrict/32872), and [Velocity](https://bstats.org/plugin/velocity/georestrict/32873) without player names or IPs.

For full command tables, permissions, and configuration options, see the [Commands Guide](https://georestrict-docs.pages.dev/commands) and [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Drop `georestrict-2.2.0.jar` into `plugins/` (or your loader's `georestrict-<loader>-2.2.0.jar` into `mods/`).
2. Restart once to generate `config.yml` and the local cache file.
3. Set `countryMode` and `countries`, then adjust `vpnCheckEnabled` or `blockOnLookupFailure` to match your server.
4. Run `/georestrict reload` and verify rules with `/georestrict check <ip>`.

### Useful Links
For the latest jars and quick updates, head to [demonz.org](https://demonz.org).

Full setup guides, commands, permissions, and API docs live on the [wiki](https://georestrict-docs.pages.dev/). Read the [Privacy Policy](https://georestrict-docs.pages.dev/privacy) and [Terms](https://georestrict-docs.pages.dev/terms) before using the default public lookup gateway.

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [open an issue on GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues).

Sponsored by [Nexeu Hosting](https://nexeu.zip/). Originally created by linuxaddict; maintained by Demonz Development.
