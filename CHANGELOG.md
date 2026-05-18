# Changelog

All notable changes to this project will be documented in this file.

The format loosely follows Keep a Changelog, and this project aims to use semantic versioning.

## [1.0.0] - 2026-05-18

### Added
- Initial Maven/JitPack-ready package.
- `UpdateChecker` with sync (`checkNow`) and async (`checkNowAsync`) APIs.
- Optional GitHub token support for private repositories and higher API rate limits.
- GitHub Releases integration via `/repos/{owner}/{repo}/releases/latest`.
- `UpdateResult` model with update metadata and structured error reporting.
- Semver-first version comparison with fallback comparison for non-semver tags.
- Unit tests for version comparison, API response handling, and sync/async parity.
- `ModrinthUpdateChecker` with sync/async checks via Modrinth public API.
- Modrinth query support for `loaders`, `gameVersions`, and `includeChangelog`.
- Optional Modrinth auth token support and rate-limit/HTTP error mapping.
- `HangarUpdateChecker` for PaperMC Hangar project versions.
- `SpigotLegacyUpdateChecker` using Spigot's legacy update endpoint.
- `CurseForgeUpdateChecker` for CurseForge project file version discovery.
- `MavenMetadataUpdateChecker` for `maven-metadata.xml` based version checks.
- New `UpdateSource` abstraction implemented by all platform checkers.
- New `ChainedUpdateChecker` and `ChainedUpdateResult` for primary/backup fallback chains.
