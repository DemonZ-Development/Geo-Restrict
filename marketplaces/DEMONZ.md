[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220b)](https://demonz.org)
# GeoRestrict

GeoRestrict lets you allow or block connections by country, ASN, VPN or proxy flags, and local network addresses using a single YAML config. It runs with no remote dashboard and enforces the same rules across Minecraft servers, proxies, Pumpkin, and standalone Java processes.

It is:

* **configurable** - run country and ASN rules in `BLOCKLIST`, `ALLOWLIST`, or `DISABLED` mode, edit VPN keywords, and write your own kick messages.
* **local-first** - caches recent lookups on disk (30-day TTL, 100,000-entry default cap) with debounced atomic writes and scheduled expiry cleanup.
* **clear during outages** - blocks uncached joins when lookups fail (`blockOnLookupFailure: true`); flip it to `false` to allow joins during gateway downtime.
* **one rule engine everywhere** - shares the same config format and lookup logic across Java plugins, mod loaders, Pumpkin WASI, and standalone mode.
* **developer-friendly** - exposes `GeoRestrictAPI.lookup(ip)` and `GeoRestrictService.lookup(ip)` for async country, ASN, and hosting checks without kicking players.
* **free and open source** - licensed under GPL-3.0-or-later with source code on GitHub.

### Pick the Right File

* **Servers and proxies (`georestrict-2.2.0.jar`)** - one Java 17 bytecode jar for Paper, Purpur, Spigot, Bukkit, Folia, Velocity, BungeeCord, and Waterfall. Config: `plugins/GeoRestrict/config.yml`.
* **Mod loaders and extensions** - separate jars for Fabric (`georestrict-fabric-2.2.0.jar`), Forge (`georestrict-forge-2.2.0.jar`), NeoForge (`georestrict-neoforge-2.2.0.jar`), SpongeAPI 12+ (`georestrict-sponge-2.2.0.jar`), and Geyser API 2.9 (`georestrict-geyser-2.2.0.jar`). Fabric, Forge, and NeoForge cover Minecraft 1.20 through 26.4.x. Config: `config/georestrict/config.yml` on Fabric/Forge/NeoForge.
* **Pumpkin (`georestrict-pumpkin-2.2.0.wasm`)** - native Rust `wasm32-wasip3` plugin for Java and Bedrock admission with no Java bridge required. Config: `plugins/data/georestrict/config.yml`.
* **Standalone (`georestrict-standalone-2.2.0.jar`)** - run outside a game server in `admission` mode (loopback HTTP `GET /health` and `POST /check` with Bearer `admission.token`) or `gateway` mode (TCP login filter binding `127.0.0.1` by default).

### Also Included

* **Lookup path and self-hosting** - cache misses hit `gatewayUrl`. The repo includes the Cloudflare Worker gateway (24-hour Cache API, IPinfo Lite primary, optional IP-API Pro) and the `vps-gateway/` fallback server using local DB-IP Lite Country and ASN MMDB files.
* **Local and host guards** - `blockLocalConnections` and `blockOwnHostConnections` ship `false`; enable them only where real player socket addresses reach GeoRestrict.
* **Defaults and optional hooks** - country `BLOCKLIST` (`CN`, `RU`, `KP`, `IR`), `asnMode: DISABLED`, `vpnCheckEnabled: true`, `discord.webhook: ""` (`maskIp: true`, `logAllowed: false`), Floodgate support (`floodgate.enabled: true`, bypass flags `false`), `georestrict.bypass` (default `false`) on Bukkit-compatible servers, `updateCheck: true` (`updateSource: auto`), and seasonal notices (`events.enabled: true`).
* **Privacy and metrics** - player IPs go to `gatewayUrl` only on cache misses. Aggregate bStats metrics cover [Bukkit](https://bstats.org/plugin/bukkit/georestrict/32871), [BungeeCord](https://bstats.org/plugin/bungeecord/georestrict/32872), and [Velocity](https://bstats.org/plugin/velocity/georestrict/32873) without player names or IPs.

For full command tables, permissions, and config keys, see the [Commands Guide](https://georestrict-docs.pages.dev/commands) and [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Put your matching jar in `plugins/` or `mods/`, or put `georestrict-pumpkin-2.2.0.wasm` in Pumpkin's `plugins/` folder (for headless Pumpkin, pre-approve `fs.read.data`, `fs.write.data`, and `http.outbound` under `[plugins.overrides."georestrict"]` in `pumpkin.toml`).
2. Start the server once to generate `config.yml` and the local cache file.
3. Edit `countryMode`, `countries`, and optional ASN, VPN, or local rules.
4. Run `/georestrict reload` (or `/gr reload` on Pumpkin) and test with `/georestrict check <ip>`. For standalone mode, run `java -jar georestrict-standalone-2.2.0.jar admission config/georestrict 27651` or `gateway config/georestrict 25565 127.0.0.1 25566`.

### Useful Links
Full setup guides, commands, permissions, and API docs live on the [wiki](https://georestrict-docs.pages.dev/). Read the [Privacy Policy](https://georestrict-docs.pages.dev/privacy) and [Terms](https://georestrict-docs.pages.dev/terms) before pointing traffic at the default lookup gateway.

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

Source code lives on [GitHub](https://github.com/DemonZ-Development/Geo-Restrict). If you run into a bug, please [open an issue](https://github.com/DemonZ-Development/Geo-Restrict/issues).
