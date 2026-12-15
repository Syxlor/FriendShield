# Security Policy

## Supported Versions

Only the latest release of **FriendShield** (`1.0.2`) across the 29 supported stable Minecraft versions (`1.19.1`–`26.4`) receives fixes and updates.

## Reporting a Vulnerability

If you discover a security issue (for example, in `.fhprofile` validation, JSON persistence, path handling, or identity resolution), please report it responsibly **instead of opening a public issue**:

- Open a private **GitHub Security Advisory** under this repository's **Security → Advisories → New draft security advisory** page (`https://github.com/Syxlor/FriendShield/security/advisories/new`).

Please include:
1. Affected Minecraft and FriendShield version.
2. Steps to reproduce or proof-of-concept `.fhprofile` / config payload.
3. Expected vs. observed behavior.

## Security Design Highlights

- Strictly client-side mod; zero telemetry, remote update checks, or background network listeners.
- `.fhprofile` files are treated as untrusted input with `1 MiB` size bounds, `2,000` entry limits, explicit field allowlists, and path-traversal rejection.
- Modrinth publishing workflows consume `MODRINTH_TOKEN` solely via GitHub Actions Secrets or environment variables; secrets are never stored in source files.
