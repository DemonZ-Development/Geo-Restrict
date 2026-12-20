[CENTER][URL='https://demonz.org'][IMG]https://georestrict-docs.pages.dev/assets/georestrict-banner.webp?rev=20261220a[/IMG][/URL][/CENTER]

[SIZE=6][B]GeoRestrict[/B][/SIZE]

GeoRestrict is a geographic access control plugin for Minecraft servers and proxies. It filters player joins by country, ASN, VPN or proxy flags, and local addresses using a readable [FONT=Courier New]config.yml[/FONT], with no required dependencies and no remote dashboard.

It is:

[LIST]
[*][B]configurable[/B] - run country and ASN rules in [FONT=Courier New]BLOCKLIST[/FONT], [FONT=Courier New]ALLOWLIST[/FONT], or [FONT=Courier New]DISABLED[/FONT] mode and customize VPN keywords and kick messages.
[*][B]local-first[/B] - keeps recent lookups in a bounded JSON cache (30-day TTL, 100,000-entry default cap) with debounced atomic writes and automatic expiry cleanup.
[*][B]clear during outages[/B] - blocks uncached joins when the lookup gateway fails ([FONT=Courier New]blockOnLookupFailure: true[/FONT]); flip it to [FONT=Courier New]false[/FONT] to fail open.
[*][B]one universal jar[/B] - targets Java 17 bytecode for Spigot, Paper, Purpur, Bukkit, Folia, BungeeCord, Waterfall, and Velocity (use the newer Java runtime required by your server).
[*][B]developer-friendly[/B] - exposes [FONT=Courier New]GeoRestrictAPI.lookup(ip)[/FONT] so plugins can inspect country, ASN, and hosting data without kicking players.
[*][B]free and open source[/B] - licensed under GPL-3.0-or-later with source code on GitHub.
[/LIST]

[SIZE=4][B]Also Included[/B][/SIZE]

[LIST]
[*][B]Local and host guards[/B] - [FONT=Courier New]blockLocalConnections[/FONT] and [FONT=Courier New]blockOwnHostConnections[/FONT] ship [FONT=Courier New]false[/FONT]; enable them only where real player socket addresses reach the server.
[*][B]Bedrock and bypass support[/B] - optional Geyser and Floodgate hooks ([FONT=Courier New]floodgate.enabled: true[/FONT], [FONT=Courier New]bypassGeorestrict: false[/FONT], [FONT=Courier New]bypassVpnCheck: false[/FONT]), plus [FONT=Courier New]georestrict.bypass[/FONT] (default [FONT=Courier New]false[/FONT]) on Bukkit-compatible backends.
[*][B]Discord notifications[/B] - off by default ([FONT=Courier New]discord.webhook: ""[/FONT]). When set, denied joins post asynchronously with [FONT=Courier New]maskIp: true[/FONT] and [FONT=Courier New]logAllowed: false[/FONT].
[*][B]Default settings[/B] - country [FONT=Courier New]BLOCKLIST[/FONT] ([FONT=Courier New]CN, RU, KP, IR[/FONT]), [FONT=Courier New]asnMode: DISABLED[/FONT], [FONT=Courier New]vpnCheckEnabled: true[/FONT], [FONT=Courier New]updateCheck: true[/FONT] ([FONT=Courier New]updateSource: auto[/FONT]), and seasonal console/admin-join notices ([FONT=Courier New]events.enabled: true[/FONT]).
[*][B]Privacy and metrics[/B] - cache misses send the connecting IP to your configured [FONT=Courier New]gatewayUrl[/FONT]. Aggregate bStats charts run on [URL='https://bstats.org/plugin/bukkit/georestrict/32871']Bukkit[/URL], [URL='https://bstats.org/plugin/bungeecord/georestrict/32872']BungeeCord[/URL], and [URL='https://bstats.org/plugin/velocity/georestrict/32873']Velocity[/URL] without player names or IPs.
[/LIST]

For full command tables, permissions, and config options, see the [URL='https://georestrict-docs.pages.dev/commands']Commands Guide[/URL] and [URL='https://georestrict-docs.pages.dev/configuration']Configuration Guide[/URL].

[SIZE=4][B]Quick Start[/B][/SIZE]
[LIST=1]
[*]Drop [FONT=Courier New]georestrict-2.2.0.jar[/FONT] into [FONT=Courier New]plugins/[/FONT].
[*]Restart once to generate [FONT=Courier New]plugins/GeoRestrict/config.yml[/FONT].
[*]Edit [FONT=Courier New]countryMode[/FONT], [FONT=Courier New]countries[/FONT], and any optional ASN or VPN rules.
[*]Run [FONT=Courier New]/georestrict reload[/FONT] and test with [FONT=Courier New]/georestrict check <ip>[/FONT].
[/LIST]

[SIZE=4][B]Useful Links[/B][/SIZE]
For the latest jars and quick updates, head to [URL='https://demonz.org']demonz.org[/URL].

Full setup guides, commands, permissions, and API docs live on the [URL='https://georestrict-docs.pages.dev/']wiki[/URL]. Read the [URL='https://georestrict-docs.pages.dev/privacy']Privacy Policy[/URL] and [URL='https://georestrict-docs.pages.dev/terms']Terms[/URL] before using the default public lookup gateway.

Support is available on [URL='https://discord.com/invite/GYsTt96ypf']Discord[/URL]. If something is unclear or you need help with setup, that is the fastest place to ask.

If you run into a bug, please [URL='https://github.com/DemonZ-Development/Geo-Restrict/issues']open an issue on GitHub[/URL].

Sponsored by [URL='https://nexeu.zip/']Nexeu Hosting[/URL]. Originally created by linuxaddict; maintained by Demonz Development.
