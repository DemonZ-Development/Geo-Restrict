# Security Policy

## Supported Versions

Security fixes target the latest stable release line:

| Version | Supported |
| --- | --- |
| `2.2.x` | Yes |
| `2.1.x` | Security fixes backported case by case |
| `< 2.1.0` | No |

## Reporting a Vulnerability

Do not open a public GitHub issue for security vulnerabilities.

Send a private report to [demonzdevelopment@gmail.com](mailto:demonzdevelopment@gmail.com) or open a private advisory on the [GitHub Security tab](https://github.com/DemonZ-Development/Geo-Restrict/security/advisories).

Include as much of the following as you can:

- Affected component (universal jar, Fabric/Forge/NeoForge/Sponge/Geyser jar, Pumpkin WASI plugin, standalone bridge/gateway, Worker, or fallback gateway)
- GeoRestrict version and server/runtime version
- Reproduction steps or a minimal proof of concept
- Potential impact and any suggested mitigation

## Response Process

- You should receive an acknowledgment within 72 hours.
- We will verify the report, assess severity, and share a fix timeline as soon as possible.
- Once a patch is ready, we coordinate disclosure and credit the reporter unless you ask to remain anonymous.

## Scope Notes

Common security-relevant areas include IP spoofing or header trust bypasses, bypasses of `blockLocalConnections` or `blockOwnHostConnections`, token verification in standalone `admission` mode or the Worker/fallback gateways, WASI permission scope in Pumpkin, and unsafe YAML or JSON handling.
