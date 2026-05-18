# Java Update Checker Library

A lightweight Java library for checking updates across multiple release platforms.

- Maven/JitPack ready
- Public GitHub API by default (free)
- Public Modrinth API by default (free)
- Hangar, Spigot legacy, CurseForge, and Maven metadata options
- Optional token support for private repos and higher rate limits
- Sync and async APIs
- Built-in chaining/fallback across multiple platforms

## Documentation

- Docs site (GitHub Pages): `https://ez-plugins.github.io/mc-plugin-update-notifier/`
- Docs source: [`docs/`](docs/)
- Start here: [`docs/index.md`](docs/index.md)

## Installation (JitPack)

1. Add JitPack repository:

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>
```

2. Add dependency:

```xml
<dependency>
    <groupId>com.github.ez-plugins</groupId>
    <artifactId>github-update-checker</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Installation (GitHub Packages)

1. Add GitHub Packages repository:

```xml
<repositories>
    <repository>
        <id>github</id>
        <url>https://maven.pkg.github.com/ez-plugins/mc-plugin-update-notifier</url>
    </repository>
</repositories>
```

2. Configure Maven credentials (`~/.m2/settings.xml`):

```xml
<servers>
    <server>
        <id>github</id>
        <username>${env.GITHUB_ACTOR}</username>
        <password>${env.GITHUB_TOKEN}</password>
    </server>
</servers>
```

3. Add dependency:

```xml
<dependency>
    <groupId>com.github.ez-plugins</groupId>
    <artifactId>github-update-checker</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Usage

### Synchronous

```java
import com.github.ezplugins.updater.UpdateChecker;
import com.github.ezplugins.updater.UpdateResult;

UpdateChecker checker = UpdateChecker.builder("PVP-Index", "pvpindex-factions", "1.2.3")
        .build();

UpdateResult result = checker.checkNow();
if (result.hasError()) {
    getLogger().warning("Update check failed: " + result.getError().orElseThrow().getMessage());
    return;
}

if (result.isUpdateAvailable()) {
    getLogger().info("Update available: " + result.getLatestTag().orElse("unknown"));
}
```

### Asynchronous (recommended for plugin startup)

```java
UpdateChecker checker = UpdateChecker.builder("PVP-Index", "pvpindex-factions", "1.2.3")
        .githubToken(System.getenv("GITHUB_TOKEN")) // optional
        .build();

checker.checkNowAsync().thenAccept(result -> {
    if (result.hasError()) {
        getLogger().warning("Update check failed: " + result.getError().orElseThrow().getMessage());
        return;
    }
    if (result.isUpdateAvailable()) {
        getLogger().info("New version: " + result.getLatestVersion().orElse("unknown"));
        getLogger().info("Release URL: " + result.getReleaseUrl().orElse("n/a"));
    }
});
```

### Modrinth (recommended for Modrinth-published plugins)

```java
import com.github.ezplugins.updater.ModrinthUpdateChecker;

ModrinthUpdateChecker checker = ModrinthUpdateChecker.builder("ezplugins-ezrtp", "1.2.3")
        .loaders(java.util.List.of("paper"))
        .gameVersions(java.util.List.of("1.21.4"))
        .includeChangelog(false)
        .userAgent("ez-plugins/ezrtp-update-checker/1.0 (https://github.com/ez-plugins/EzRTP)")
        .build();

checker.checkNowAsync().thenAccept(result -> {
    if (result.hasError()) {
        getLogger().warning("Modrinth update check failed: " + result.getError().orElseThrow().getMessage());
        return;
    }
    if (result.isUpdateAvailable()) {
        getLogger().info("New Modrinth version: " + result.getLatestVersion().orElse("unknown"));
    }
});
```

### Hangar (Paper/Velocity/Waterfall ecosystem)

```java
import com.github.ezplugins.updater.HangarUpdateChecker;

HangarUpdateChecker checker = HangarUpdateChecker.builder("EZPlugins", "MyPlugin", "1.2.0")
        .platform("PAPER")
        .build();
```

### SpigotMC legacy endpoint

```java
import com.github.ezplugins.updater.SpigotLegacyUpdateChecker;

SpigotLegacyUpdateChecker checker = SpigotLegacyUpdateChecker.builder(123456, "1.2.0")
        .build();
```

### CurseForge API (API key optional but often required by deployment)

```java
import com.github.ezplugins.updater.CurseForgeUpdateChecker;

CurseForgeUpdateChecker checker = CurseForgeUpdateChecker.builder(12345, "1.2.0")
        .apiKey(System.getenv("CURSEFORGE_API_KEY"))
        .build();
```

### Maven repository metadata (`maven-metadata.xml`)

```java
import com.github.ezplugins.updater.MavenMetadataUpdateChecker;

MavenMetadataUpdateChecker checker = MavenMetadataUpdateChecker.builder(
        "https://repo1.maven.org/maven2/com/example/my-lib/maven-metadata.xml",
        "1.2.0"
).build();
```

### Chaining (primary + backup platform)

```java
import com.github.ezplugins.updater.ChainedUpdateChecker;
import com.github.ezplugins.updater.ChainedUpdateResult;

UpdateChecker github = UpdateChecker.builder("PVP-Index", "pvpindex-factions", "1.2.3").build();
ModrinthUpdateChecker modrinth = ModrinthUpdateChecker.builder("pvpindex-factions", "1.2.3")
        .loaders(java.util.List.of("paper"))
        .gameVersions(java.util.List.of("1.21.4"))
        .build();

ChainedUpdateResult chained = ChainedUpdateChecker.builder()
        .primary(github)
        .backup(modrinth)
        .build()
        .checkNow();

if (chained.getResult().hasError()) {
    getLogger().warning("All update sources failed: " + chained.getFailuresBySource().keySet());
} else {
    getLogger().info("Used source: " + chained.getSourceUsed().orElse("unknown"));
}
```

## API Notes

- Latest release endpoint: `GET /repos/{owner}/{repo}/releases/latest`
- Unauthenticated requests are supported for public repositories.
- Optional token (`githubToken(...)`) enables private repository checks and higher rate limits.
- Version comparison uses semver when possible, then a fallback strategy for non-semver tags.
- Modrinth endpoint: `GET /project/{id|slug}/version` (with optional filters).
- Modrinth unauthenticated checks work for public projects; optional token (`authToken(...)`) supports private access when available.
- Modrinth requires a uniquely identifying `User-Agent`; set `userAgent(...)` to your project identity.
- Hangar checker uses the versions API route and returns the newest listed version.
- Spigot checker uses `https://api.spigotmc.org/legacy/update.php?resource=<id>`.
- CurseForge checker reads project file data from the CurseForge API and supports `x-api-key`.
- Maven metadata checker reads `<latest>`, `<release>`, or the newest `<version>` from `maven-metadata.xml`.

## Changelog and Releases

- See [CHANGELOG.md](CHANGELOG.md) for release history.
- Tag releases with semver-like tags (for example `v1.2.0`) for best comparison behavior.
- GitHub Actions publishes to GitHub Packages on GitHub Release publication.
- JitPack compatibility is validated on version tags.
- GitHub Pages publishes documentation from `docs/` via `.github/workflows/docs-pages.yml`.
