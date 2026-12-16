package in.maheshlangote.logdispatch.core;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Servlet-agnostic health check and per-IP rate limiting support.
 */
public class LogDispatchHealthSupport {

    private static final int MAX_REQUESTS_PER_MINUTE = 60;
    private static final long WINDOW_SIZE_MS = 60000L;

    private final boolean enabled;
    private final Instant startupTime;
    private final ConcurrentHashMap<String, AtomicInteger> requestCounts = new ConcurrentHashMap<>();
    private volatile long currentWindowStart = System.currentTimeMillis();

    public LogDispatchHealthSupport(boolean enabled) {
        this.enabled = enabled;
        this.startupTime = Instant.now();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public ResponseEntity<Map<String, Object>> disabledResponse() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "DISABLED");
        response.put("message", "LogDispatch is disabled.");
        return ResponseEntity.ok(response);
    }

    public ResponseEntity<Map<String, Object>> checkHealth(String clientIp) {
        if (!isAllowed(clientIp)) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("status", "RATE_LIMITED");
            errorResponse.put("message", "Too many requests. Limit is 60 requests per minute.");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(errorResponse);
        }

        long uptimeSeconds = Instant.now().getEpochSecond() - startupTime.getEpochSecond();

        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("startupTime", startupTime.toString());
        response.put("uptimeSeconds", uptimeSeconds);

        return ResponseEntity.ok(response);
    }

    public static String resolveClientIp(String xForwardedFor, String remoteAddr) {
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return remoteAddr;
    }

    private boolean isAllowed(String ip) {
        long now = System.currentTimeMillis();
        if (now - currentWindowStart > WINDOW_SIZE_MS) {
            synchronized (this) {
                if (now - currentWindowStart > WINDOW_SIZE_MS) {
                    requestCounts.clear();
                    currentWindowStart = now;
                }
            }
        }

        int count = requestCounts.computeIfAbsent(ip, k -> new AtomicInteger(0)).incrementAndGet();
        return count <= MAX_REQUESTS_PER_MINUTE;
    }
}
