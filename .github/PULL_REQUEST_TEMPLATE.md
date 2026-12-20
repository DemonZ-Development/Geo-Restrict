## Summary

Describe what changed and why.

## Component

- [ ] Universal Java plugin (Paper / Folia / Spigot / Bukkit / Velocity / BungeeCord / Waterfall)
- [ ] Mod / extension adapter (Fabric / Forge / NeoForge / Sponge / Geyser)
- [ ] Pumpkin WASI plugin
- [ ] Standalone bridge / gateway
- [ ] Cloudflare Worker / fallback gateway
- [ ] Docs / assets / community files

## Verification

- [ ] `mvn -B clean verify` (if root Java code changed)
- [ ] `mvn -B -f mods/pom.xml clean verify` (if `mods/` changed)
- [ ] `mvn -B -f test/pom.xml clean test` (if runtime/policy behavior changed)
- [ ] `worker/` and `vps-gateway/` checks and tests (if gateway code changed)
- [ ] `adapters/pumpkin` fmt, clippy, test, and `wasm32-wasip3` build (if Pumpkin changed)
- [ ] Docs/config defaults updated where user-facing behavior changed

## Checklist

- [ ] No tokens, webhook URLs, or private player IPs included
- [ ] Changes stay focused on a single topic
