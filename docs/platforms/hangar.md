---
title: Hangar Platform
---

Class: `HangarUpdateChecker`

## Required options

- `author`  
  Hangar author/org namespace.
- `project`  
  Hangar project slug/name.
- `currentVersion`  
  Current plugin version.

## Optional options

- `platform(String platform)`  
  Platform filter (for example `PAPER`, `VELOCITY`, `WATERFALL`).  
  Default: `PAPER`
- `apiBaseUrl(String apiBaseUrl)`  
  Override API base URL.  
  Default: `https://hangar.papermc.io/api/v1`
- `userAgent(String userAgent)`  
  Request user agent.  
  Default: `ez-plugins/hangar-update-checker/1.0`
- `timeout(Duration timeout)`  
  HTTP request timeout. Default: `8s`.

## Example

```java
HangarUpdateChecker checker = HangarUpdateChecker.builder("EZPlugins", "MyPlugin", "1.2.0")
        .platform("PAPER")
        .build();
```
