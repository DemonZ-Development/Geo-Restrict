# Contributing to GeoRestrict

Thank you for helping improve GeoRestrict. Bug reports, docs fixes, test coverage, and focused pull requests are all welcome.

## Before You Start

- Search existing [issues](https://github.com/DemonZ-Development/Geo-Restrict/issues) and pull requests before opening a new one.
- For quick setup questions or design discussions, ask on [Discord](https://discord.com/invite/GYsTt96ypf) or email [demonzdevelopment@gmail.com](mailto:demonzdevelopment@gmail.com).
- Report security vulnerabilities privately following [SECURITY.md](SECURITY.md), never in a public issue.

## Local Setup

Requirements:

- JDK 17+ (JDK 21 recommended for integration tests)
- Maven 3.9+
- Node.js 22+ (for `worker/` and `vps-gateway/`)
- Rust with `wasm32-wasip3` (for `adapters/pumpkin/`)

## Running Checks

```bash
mvn -B clean verify
mvn -B -f mods/pom.xml clean verify
mvn -B -f test/pom.xml clean test
```

For the gateways:

```bash
node --check worker/src/index.js
npm --prefix worker test
node --check vps-gateway/src/server.js
npm --prefix vps-gateway test
```

For the Pumpkin WASI component:

```bash
cargo fmt --check --manifest-path adapters/pumpkin/Cargo.toml
cargo clippy --locked --manifest-path adapters/pumpkin/Cargo.toml --target wasm32-wasip3 --lib -- -D warnings
cargo test --locked --manifest-path adapters/pumpkin/Cargo.toml --lib
cargo build --locked --release --target wasm32-wasip3 --manifest-path adapters/pumpkin/Cargo.toml
```

## Pull Request Guidelines

- Keep each pull request focused on a single change.
- Match the existing code style and avoid unrelated formatting churn.
- Add or update tests when changing behavior in policy rules, cache persistence, update checks, or runtime adapters.
- Verify relevant build and test suites pass before submitting.
- Update documentation or config defaults when adding user-facing settings.

## License

By contributing, you agree that your contributions will be licensed under GPL-3.0-or-later, matching [LICENSE](LICENSE).
