# Recommended Settings Guide

This guide provides recommended **LogDispatch** configurations for **Production**, **Staging / QA**, and **Local Development** environments, along with explanations for every setting in [`LogDispatchProperties`](logdispatch-core/src/main/java/in/maheshlangote/logdispatch/config/LogDispatchProperties.java).

---

## Recommended Production Configuration

Use this baseline for production services to capture all errors and slow endpoints while avoiding storage bloat and sensitive-data leaks.

### `application.yml`

```yaml
logdispatch:
  enabled: true
  server-url: "${LOGDISPATCH_SERVER_URL}"
  api-key: "${LOGDISPATCH_API_KEY}"

  # Capture errors (4xx/5xx/exceptions) and slow requests; skip fast 2xx traffic
  dispatch-mode: "errors-and-slow"
  slow-threshold-ms: 2000

  # Skip CORS preflight and probe methods
  ignore-options-requests: true
  exclude-methods: "OPTIONS,HEAD"

  # Exclude health checks, actuator, static assets, and API docs
  exclude-paths: "/health,/logdispatch/health,/actuator/**,/metrics/**,/swagger-ui/**,/v3/api-docs/**,/favicon.ico,/robots.txt"

  # Always mask auth, session, and credential headers
  masked-headers: "authorization,proxy-authorization,cookie,set-cookie,x-api-key,x-auth-token,x-csrf-token"

  # Set to false if strict GDPR/PII compliance requires hiding caller IPs
  include-request-ip: true

  # Keep async HTTP dispatch bounded so slow APM servers never back up threads
  timeout-ms: 3000
  max-stack-frames: 100

  health:
    enabled: true

  logs:
    enabled: true
    max-entries: 50
    min-level: "INFO"
    # Prefer include-loggers in production so only your app logs fill the 128 KB buffer
    include-loggers:
      - "com.yourcompany"
    exclude-loggers:
      - "com.zaxxer.hikari"
      - "org.apache.catalina"
      - "org.apache.tomcat"
      - "org.hibernate.SQL"
      - "io.netty"
```

### `application.properties`

```properties
logdispatch.enabled=true
logdispatch.server-url=${LOGDISPATCH_SERVER_URL}
logdispatch.api-key=${LOGDISPATCH_API_KEY}

logdispatch.dispatch-mode=errors-and-slow
logdispatch.slow-threshold-ms=2000
logdispatch.ignore-options-requests=true
logdispatch.exclude-methods=OPTIONS,HEAD
logdispatch.exclude-paths=/health,/logdispatch/health,/actuator/**,/metrics/**,/swagger-ui/**,/v3/api-docs/**,/favicon.ico,/robots.txt
logdispatch.masked-headers=authorization,proxy-authorization,cookie,set-cookie,x-api-key,x-auth-token,x-csrf-token
logdispatch.include-request-ip=true
logdispatch.timeout-ms=3000
logdispatch.max-stack-frames=100

logdispatch.health.enabled=true

logdispatch.logs.enabled=true
logdispatch.logs.max-entries=50
logdispatch.logs.min-level=INFO
logdispatch.logs.include-loggers=com.yourcompany
logdispatch.logs.exclude-loggers=com.zaxxer.hikari,org.apache.catalina,org.apache.tomcat,org.hibernate.SQL,io.netty
```

---

## Recommended Settings by Environment

| Property | Production | Staging / QA | Local Dev | Why |
| :--- | :--- | :--- | :--- | :--- |
| `logdispatch.enabled` | `true` | `true` | `true` (or `false` if offline) | Disabling locally avoids unnecessary connection warnings when no APM server is running. |
| `logdispatch.dispatch-mode` | `errors-and-slow` | `all` | `all` | `errors-and-slow` minimizes production DB/network volume; `all` lets QA inspect every request. |
| `logdispatch.slow-threshold-ms` | `2000`–`3000` | `1500` | `1000` | Flags latency regressions earlier in lower environments. |
| `logdispatch.ignore-options-requests` | `true` | `true` | `true` | Prevents browser CORS preflight `OPTIONS` requests from flooding APM storage. |
| `logdispatch.exclude-methods` | `OPTIONS,HEAD` | `OPTIONS,HEAD` | `OPTIONS` | Excludes non-business probe traffic. |
| `logdispatch.timeout-ms` | `3000` | `3000` | `2000` | Prevents slow APM ingest endpoints from holding background threads. |
| `logdispatch.max-stack-frames` | `100` | `100` | `150` | Keeps payloads compact while preserving root-cause frames in deep Spring proxy stacks. |
| `logdispatch.include-request-ip` | `true` (or `false` for PII) | `true` | `true` | Enables abuse/IP correlation (`SECURITY`); set `false` to mask as `"MASKED"`. |
| `logdispatch.health.enabled` | `true` | `true` | `true` | Exposes `GET /logdispatch/health` (rate-limited at 60 req/min per IP). |
| `logdispatch.logs.enabled` | `true` | `true` | `true` | Captures per-request execution logs up to 128 KB (`MAX_BUFFER_BYTES`). |
| `logdispatch.logs.min-level` | `INFO` or `DEBUG` | `DEBUG` | `DEBUG` | `INFO` keeps production logs concise; `DEBUG` helps trace QA/local issues. |
| `logdispatch.logs.include-loggers` | `com.yourcompany` | `com.yourcompany` | *(empty)* | Captures only your application's package logs instead of framework internals. |

---

## Security & Privacy Recommendations

1. **Never commit `logdispatch.api-key`**: Always inject via environment variables (`${LOGDISPATCH_API_KEY}`) or your secret manager.
2. **Always configure `logdispatch.masked-headers`**:
   - At minimum mask: `authorization,proxy-authorization,cookie,set-cookie,x-api-key,x-auth-token,x-csrf-token`.
   - Add any custom credential headers used by your service (for example `x-internal-secret`, `x-signature`).
3. **Exclude noisy & public probe paths** via `logdispatch.exclude-paths`:
   - `/health,/logdispatch/health,/actuator/**,/metrics/**,/swagger-ui/**,/v3/api-docs/**,/favicon.ico,/robots.txt`
   - Including `/logdispatch/health` prevents APM health polling (and `429` rate-limit responses if polled faster than 60 req/min) from generating telemetry events.
4. **Control `include-request-ip`**:
   - Keep `true` when your APM tracks brute-force / `SECURITY` events by IP.
   - Set `false` when privacy policies prohibit storing client IP addresses (values are replaced with `"MASKED"`).

---

## Performance & Noise-Reduction Recommendations

1. **Prefer `errors-and-slow` in production** (`dispatch-mode: errors-and-slow`) instead of `all`, unless you specifically need 100% traffic auditing.
2. **Set `include-loggers` to your base package** (e.g. `com.yourcompany`) so connection pool, Hibernate, and Tomcat logs do not consume the 128 KB per-request log buffer.
3. **Use `@LogDispatch(enabled = false)`** on high-frequency polling endpoints or health controllers that should never generate APM events.
4. **Keep `timeout-ms` between `2000` and `5000` ms**: LogDispatch pushes telemetry asynchronously via `CompletableFuture` and catches failures silently, so your API responses are never blocked.

---

## Related Guides

* [Severity Standard & Developer Guide](SEVERITY_GUIDE.md) — Standard severity definitions (`CRITICAL`, `ERROR`, `SECURITY`, `HTTP_FILTER_ERROR`, `WARNING`, `SUCCESS`, `INFO`) and when to use each.
* [Troubleshooting Guide](TROUBLESHOOTING.md) — Solutions for missing logs, duplicate entries, masked headers, and noisy loggers.
