## Summary

<!-- Briefly describe what this PR changes and why. -->

## Related Issues / Scope

- Closes #

## Architecture & Quality Checklist

- [ ] Pure domain/service/UI-state logic lives in `core/` (Java 17, zero Minecraft/Fabric dependencies).
- [ ] Version-specific Minecraft/Fabric changes are isolated to the matching `adapters/era-*/` directory (or `adapters/shared-client/`).
- [ ] Ran `.\gradlew.bat :core:test --no-daemon` (or `./gradlew :core:test --no-daemon`) and all tests pass.
- [ ] Rebuilt affected `:mod:build "-PtargetMc=<version>"` targets cleanly.
- [ ] Updated relevant files in `docs/`, `README.md`, and `CHANGELOG.md` (if user-facing).
- [ ] Confirmed no secrets, API keys, or local paths are included in the diff.
