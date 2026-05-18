---
title: Maven Metadata Platform
---

Class: `MavenMetadataUpdateChecker`

## Required options

- `metadataUrl`  
  Full URL to `maven-metadata.xml`.
- `currentVersion`  
  Current version to compare.

## Optional options

- `userAgent(String userAgent)`  
  Request user agent.  
  Default: `ez-plugins/maven-metadata-checker/1.0`
- `timeout(Duration timeout)`  
  HTTP request timeout. Default: `8s`.

## Version discovery behavior

Order used to resolve latest:

1. `<latest>`
2. `<release>`
3. Last `<version>` entry

## Example

```java
MavenMetadataUpdateChecker checker = MavenMetadataUpdateChecker.builder(
        "https://repo1.maven.org/maven2/com/example/my-lib/maven-metadata.xml",
        "1.2.0"
).build();
```
