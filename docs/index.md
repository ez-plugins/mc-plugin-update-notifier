# MC Plugin Update Notifier

Developer-friendly Java update checker library for Minecraft plugins.

## Highlights

- Supports GitHub Releases, Modrinth, Hangar, Spigot legacy endpoint, CurseForge, and Maven metadata.
- Consistent sync and async APIs.
- Built-in fallback chains across multiple update sources.
- JitPack and GitHub Packages ready.

## Quick Start

1. Install from JitPack or GitHub Packages.
2. Create a checker for your source.
3. Call `checkNowAsync()` on plugin startup.
4. Optionally chain a backup source.

## Documentation

- [Getting started](./guides/getting-started.md)
- [Chaining and fallback](./guides/chaining.md)
- [Platform guides](./guides/platforms.md)
- [Platform option reference](./platforms/github.md)
- [API reference](./reference/api.md)
- [Publishing and releases](./guides/publishing.md)
