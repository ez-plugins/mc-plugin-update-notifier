---
title: Spigot Legacy Platform
---

Class: `SpigotLegacyUpdateChecker`

## Required options

- `resourceId`  
  Numeric Spigot resource ID.
- `currentVersion`  
  Current plugin version.

## Optional options

- `baseUrl(String baseUrl)`  
  Override legacy API endpoint base URL.  
  Default: `https://api.spigotmc.org/legacy/update.php`
- `userAgent(String userAgent)`  
  Request user agent.  
  Default: `ez-plugins/spigot-update-checker/1.0`
- `timeout(Duration timeout)`  
  HTTP request timeout. Default: `8s`.

## Example

```java
SpigotLegacyUpdateChecker checker = SpigotLegacyUpdateChecker.builder(123456, "1.2.0")
        .build();
```
