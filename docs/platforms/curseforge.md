---
title: CurseForge Platform
---

Class: `CurseForgeUpdateChecker`

## Required options

- `modId`  
  Numeric CurseForge project/mod ID.
- `currentVersion`  
  Current plugin version.

## Optional options

- `apiKey(String apiKey)`  
  Optional API key (`x-api-key` header).
- `apiBaseUrl(String apiBaseUrl)`  
  Override API base URL.  
  Default: `https://api.curseforge.com/v1`
- `userAgent(String userAgent)`  
  Request user agent.  
  Default: `ez-plugins/curseforge-update-checker/1.0`
- `timeout(Duration timeout)`  
  HTTP request timeout. Default: `8s`.

## Example

```java
CurseForgeUpdateChecker checker = CurseForgeUpdateChecker.builder(12345, "1.2.0")
        .apiKey(System.getenv("CURSEFORGE_API_KEY"))
        .build();
```
