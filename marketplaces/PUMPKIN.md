[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220b)](https://demonz.org)
# GeoRestrict for Pumpkin

GeoRestrict for Pumpkin is a native Rust WebAssembly (`wasm32-wasip3`) access control plugin for [Pumpkin](https://github.com/Pumpkin-MC/Pumpkin). It filters Java and Bedrock joins by country, ASN, VPN or proxy flags, and local addresses inside Pumpkin's runtime with no Java bridge required.

It is:

* **native WASI** - compiled against `pumpkin-plugin-api` (`0.3.0+26.4-26.70`) for direct execution inside Pumpkin.
* **dual-edition** - checks Java joins on `AsyncPlayerPreLoginEvent` and native Bedrock joins on `PlayerLoginEvent` using socket IPs from Pumpkin's events.
* **local-first** - caches lookups in `plugins/data/georestrict/cache.json` (30-day TTL, 100,000-entry default cap).
* **configurable** - supports `BLOCKLIST`, `ALLOWLIST`, and `DISABLED` country/ASN modes, editable VPN keywords, and custom kick messages.
* **predictable on outages** - blocks uncached joins when the gateway fails (`blockOnLookupFailure: true`); flip it to `false` to fail open.
* **free and open source** - licensed under GPL-3.0-or-later with full source code on GitHub.

### Also Included

* **Local filtering** - `blockLocalConnections` defaults to `false`; adding `LOCAL` to a country `BLOCKLIST` also blocks loopback, LAN, link-local, and unique-local IPv6 joins with `kickMessageCountry`.
* **Commands and permission** - `/gr info`, `/gr reload`, `/gr check <ip>`, and `/gr cache clear` (aliased to `/georestrict`), gated by `georestrict:admin` (default op level 3).
* **Discord webhooks** - off by default (`discord.webhook: ""`). Denied joins post asynchronously with `maskIp: true` and `logAllowed: false`.
* **Required WASI permissions** - requests `fs.read.data`, `fs.write.data`, and `http.outbound`. For headless servers, pre-approve them in `pumpkin.toml` under `[plugins.overrides."georestrict"]`.

For full configuration details, see the [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Place `georestrict-pumpkin-2.2.0.wasm` into Pumpkin's `plugins/` folder.
2. Start Pumpkin once (or add `allowed_permissions = ["fs.read.data", "fs.write.data", "http.outbound"]` under `[plugins.overrides."georestrict"]` in `pumpkin.toml` for headless startup).
3. Edit the generated `plugins/data/georestrict/config.yml` (defaults: country `BLOCKLIST` of `CN`, `RU`, `KP`, `IR`; `asnMode: DISABLED`; `vpnCheckEnabled: true`; `updateCheck: true`).
4. Changes apply automatically on the next join, or run `/gr reload` and test with `/gr check <ip>`.

Build from source with:
```bash
rustup target add wasm32-wasip3
cargo build --locked --release --target wasm32-wasip3 --manifest-path adapters/pumpkin/Cargo.toml
```

### Useful Links
For the latest builds and quick updates, head to [demonz.org](https://demonz.org).

Full setup guides and policy details live on the [wiki](https://georestrict-docs.pages.dev/), [Privacy Policy](https://georestrict-docs.pages.dev/privacy), and [Terms](https://georestrict-docs.pages.dev/terms).

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [open an issue on GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues).
