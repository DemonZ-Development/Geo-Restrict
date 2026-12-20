[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220a)](https://demonz.org)
# GeoRestrict

GeoRestrict is a geographic access control plugin and server-side mod for Minecraft. It allows or blocks player connections by country, ASN, VPN or proxy flags, and local addresses using a single `config.yml`, with no required dependencies and no hosted panel.

It is:

* **rule-driven** - configure country and ASN lists in `BLOCKLIST`, `ALLOWLIST`, or `DISABLED` mode and tune your own VPN keyword list and kick messages.
* **local-first** - stores recent lookups in a bounded local JSON cache (30-day TTL, 100,000-entry cap) with debounced atomic writes and automatic expiry pruning.
* **explicit on failures** - blocks uncached joins when lookups fail (`blockOnLookupFailure: true`); set it to `false` to allow joins during gateway outages.
* **multi-platform** - ships `georestrict-2.2.0.jar` for Bukkit, Spigot, Paper, Purpur, Folia, BungeeCord, Waterfall, and Velocity, plus separate jars for Fabric, Forge, NeoForge, Sponge, and Geyser (Java 17 bytecode; Minecraft 1.20 through 26.4.x on Fabric/Forge/NeoForge; newer servers need newer Java).
* **developer-ready** - includes `GeoRestrictAPI.lookup(ip)` for plugins and mods that need country, ASN, and hosting data without kicking players.
* **free and open source** - released under GPL-3.0-or-later with source code on GitHub.

### Also Included

* **Local and host guards** - `blockLocalConnections` and `blockOwnHostConnections` ship `false` by default; enable them only where real client IPs are visible.
* **Bedrock and bypass options** - optional Geyser and Floodgate support (`floodgate.enabled: true`, `bypassGeorestrict: false`, `bypassVpnCheck: false`), plus `georestrict.bypass` (default `false`) on Bukkit-compatible servers.
* **Discord webhooks** - disabled by default (`discord.webhook: ""`). Denied joins post asynchronously with `maskIp: true` and `logAllowed: false`.
* **Default settings** - country `BLOCKLIST` (`CN`, `RU`, `KP`, `IR`), `asnMode: DISABLED`, `vpnCheckEnabled: true`, `updateCheck: true` (`updateSource: auto`), and seasonal console/admin-join notices (`events.enabled: true`).
* **Privacy & metrics** - cache misses send the connecting IP to your configured `gatewayUrl`; optional aggregate bStats charts cover [Bukkit](https://bstats.org/plugin/bukkit/georestrict/32871), [BungeeCord](https://bstats.org/plugin/bungeecord/georestrict/32872), and [Velocity](https://bstats.org/plugin/velocity/georestrict/32873).

For full command tables, permissions, and config references, see the [Commands Guide](https://georestrict-docs.pages.dev/commands) and [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Put `georestrict-2.2.0.jar` in `plugins/` (or the matching `georestrict-<loader>-2.2.0.jar` in `mods/`).
2. Restart once to generate `config.yml` and the local cache file.
3. Adjust `countryMode`, `countries`, and optional ASN or VPN rules.
4. Run `/georestrict reload` and check an address with `/georestrict check <ip>`.

### Useful Links
For the latest jars and quick updates, head to [demonz.org](https://demonz.org).

Full setup guides, commands, permissions, and API docs live on the [wiki](https://georestrict-docs.pages.dev/). Read the [Privacy Policy](https://georestrict-docs.pages.dev/privacy) and [Terms](https://georestrict-docs.pages.dev/terms) before using the default public lookup gateway.

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [open an issue on GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues).

Sponsored by [Nexeu Hosting](https://nexeu.zip/). Originally created by linuxaddict; maintained by Demonz Development.
