[![GeoRestrict](https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220a)](https://demonz.org)
# GeoRestrict Standalone

GeoRestrict Standalone packages the GeoRestrict rule engine, local JSON cache, and gateway client into a headless Java 17+ jar. Run it outside any game server as a loopback HTTP admission bridge or a TCP login proxy gate.

It is:

* **dependency-free** - bundles `georestrict-core`, Gson, SnakeYAML, and SLF4J Simple with no Bukkit, Velocity, or mod-loader APIs required.
* **two runtime modes** - `admission` serves loopback `GET /health` and `POST /check` protected by a Bearer token; `gateway` filters Minecraft login handshakes before forwarding to a backend.
* **local-first** - caches lookups in `geo_cache.json` (30-day TTL, 100,000-entry default cap) with debounced atomic saves and hot config reload every 2 seconds.
* **safe defaults** - binds `gateway` to `127.0.0.1` unless you override `-Dgeorestrict.bind`, and keeps `blockLocalConnections` and `blockOwnHostConnections` off (`false`).
* **embeddable** - reuse `georestrict-core` directly in Java code via `GeoRestrictService.lookup(ip)`.
* **free and open source** - licensed under GPL-3.0-or-later with full source code on GitHub.

### Also Included

* **Default policy** - country `BLOCKLIST` (`CN`, `RU`, `KP`, `IR`), `asnMode: DISABLED`, `vpnCheckEnabled: true`, `blockOnLookupFailure: true`, `updateCheck: true` (`updateSource: auto`), and `discord.webhook: ""`.
* **Token auth** - `admission` creates `admission.token` (mode `0600` on POSIX) inside your config directory and rejects requests missing `Authorization: Bearer <token>`.
* **Legacy handshake flag** - pass `-Dgeorestrict.legacy=true` in `gateway` mode when fronting legacy clients.

For full configuration keys and outage rules, see the [Configuration Guide](https://georestrict-docs.pages.dev/configuration).

### Quick Start
1. Run `java -jar georestrict-standalone-2.2.0.jar` once to print the exact mode arguments.
2. Start the HTTP bridge with `java -jar georestrict-standalone-2.2.0.jar admission config/georestrict 27651` (or `gateway config/georestrict 25565 127.0.0.1 25566`).
3. Edit `config/georestrict/config.yml`; changes reload automatically within 2 seconds.
4. For embedded Java apps, add `georestrict-core` and call `service.lookup("8.8.8.8")`:

```java
import com.google.gson.Gson;
import java.io.File;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zip.linuxaddict.georestrict.ConfigLoader;
import zip.linuxaddict.georestrict.GeoCache;
import zip.linuxaddict.georestrict.GeoConfig;
import zip.linuxaddict.georestrict.GeoRestrictService;

Logger logger = LoggerFactory.getLogger("GeoRestrict");
File dataFolder = new File("config/georestrict");
GeoConfig config = ConfigLoader.load(new File(dataFolder, "config.yml"));
GeoCache cache = new GeoCache(new File(dataFolder, "geo_cache.json"), new Gson(), logger);
cache.load();
GeoRestrictService service = new GeoRestrictService(config, logger, cache);

service.lookup("8.8.8.8").thenAccept(response -> {
    if (response != null) {
        System.out.println("Country: " + response.countryCode);
        System.out.println("ASN: " + response.asn);
        System.out.println("Hosting: " + response.isHosting);
    }
});
```

### Useful Links
For the latest jars and quick updates, head to [demonz.org](https://demonz.org).

Full setup guides and policy details live on the [wiki](https://georestrict-docs.pages.dev/), [Privacy Policy](https://georestrict-docs.pages.dev/privacy), and [Terms](https://georestrict-docs.pages.dev/terms).

Support is available on [Discord](https://discord.com/invite/GYsTt96ypf). If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [open an issue on GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues).
