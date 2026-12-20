[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220b)](https://demonz.org)
# GeoRestrict

GeoRestrict is a geographic access control plugin and server-side mod for Minecraft networks. It evaluates country, ASN, VPN or proxy flags, and local network rules from a plain `config.yml`, with no required dependencies and no subscription panel.

It is:

* **configurable** - run country and ASN rules in `BLOCKLIST`, `ALLOWLIST`, or `DISABLED` mode with custom kick messages and an editable VPN keyword list.
* **local-first** - stores recent lookups in a bounded JSON cache (30-day TTL, 100,000-entry default cap) using debounced atomic writes and expiry pruning.
* **explicit on outages** - blocks uncached joins when the lookup gateway fails (`blockOnLookupFailure: true`); switch to `false` to allow traffic during an outage.
* **cross-platform** - ships one universal Java 17 bytecode jar for Paper, Purpur, Spigot, Bukkit, Folia, Velocity, BungeeCord, and Waterfall, plus dedicated builds for Fabric, Forge, NeoForge, Sponge, Geyser, Pumpkin WASI, and standalone mode.
* **developer-friendly** - exposes `GeoRestrictAPI.lookup(ip)` so plugins and mods can read country, ASN, and hosting data without kicking players.
* **free and open source** - licensed under GPL-3.0-or-later with source code on GitHub.

### Also Included

* **Local and host guards** - `blockLocalConnections` and `blockOwnHostConnections` ship `false`; enable them only where real player socket addresses are visible.
* **Bedrock and bypass support** - optional Geyser and Floodgate hooks (`floodgate.enabled: true`, `bypassGeorestrict: false`, `bypassVpnCheck: false`), plus `georestrict.bypass` (default `false`) on Bukkit-compatible backends.
* **Discord webhook alerts** - off by default (`discord.webhook: ""`). Denied joins post on an async thread with `maskIp: true` and `logAllowed: false`.
* **Default settings** - country `BLOCKLIST` (`CN`, `RU`, `KP`, `IR`), `asnMode: DISABLED`, `vpnCheckEnabled: true`, `updateCheck: true` (`updateSource: auto`), and seasonal console/admin-join notices (`events.enabled: true`).
* **Privacy & metrics** - cache misses send the connecting IP to your configured `gatewayUrl`; aggregate bStats metrics cover [Bukkit](https://bstats.org/plugin/bukkit/georestrict/32871), [BungeeCord](https://bstats.org/plugin/bungeecord/georestrict/32872), and [Velocity](https://bstats.org/plugin/velocity/georestrict/32873).

For full command tables, permissions, and config keys, see the [Commands Guide](https://georestrict-docs.pages.dev/commands) and [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Drop `georestrict-2.2.0.jar` into `plugins/` (or the matching `georestrict-<loader>-2.2.0.jar` into `mods/`).
2. Restart once to generate `config.yml` and the local cache file.
3. Set `countryMode`, `countries`, and optional ASN or VPN rules.
4. Run `/georestrict reload`, then confirm results with `/georestrict check <ip>`.

### Useful Links
For the latest jars and quick updates, head to [demonz.org](https://demonz.org).

Full setup guides, commands, permissions, and API docs live on the [wiki](https://georestrict-docs.pages.dev/). Read the [Privacy Policy](https://georestrict-docs.pages.dev/privacy) and [Terms](https://georestrict-docs.pages.dev/terms) before using the default public lookup gateway.

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [open an issue on GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues).

Sponsored by [Nexeu Hosting](https://nexeu.zip/).
