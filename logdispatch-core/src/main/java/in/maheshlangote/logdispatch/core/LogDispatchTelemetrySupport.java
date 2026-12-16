package in.maheshlangote.logdispatch.core;

import com.sun.management.OperatingSystemMXBean;
import in.maheshlangote.logdispatch.LogDispatchContext;
import in.maheshlangote.logdispatch.LogDispatchPayload;
import in.maheshlangote.logdispatch.LogDispatchVersion;
import in.maheshlangote.logdispatch.annotation.LogSeverity;
import in.maheshlangote.logdispatch.config.DispatchMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.client.RestTemplate;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

/**
 * Servlet-agnostic core telemetry filtering, formatting, health sampling, and async dispatch support.
 */
public class LogDispatchTelemetrySupport {

    private static final Logger log = LoggerFactory.getLogger(LogDispatchTelemetrySupport.class);

    public static final int DEFAULT_MAX_STACK_FRAMES = 100;
    public static final int MAX_PAYLOAD_SIZE = 128 * 1024; // 128 KB
    public static final long LARGE_PAYLOAD_THRESHOLD = 500 * 1024; // 500 KB

    private static final AntPathMatcher ANT_PATH_MATCHER = new AntPathMatcher();

    private final boolean enabled;
    private final String serverUrl;
    private final String apiKey;
    private final RestTemplate restTemplate;
    private final int timeoutMs;
    private final Set<String> maskedHeaders;
    private final List<String> excludePaths;
    private final List<String> excludeMethods;
    private final boolean ignoreOptionsRequests;
    private final Executor dispatchExecutor;
    private final int maxStackFrames;
    private final DispatchMode dispatchMode;
    private final int slowThresholdMs;
    private final boolean includeRequestIp;

    public LogDispatchTelemetrySupport(
            boolean enabled,
            String serverUrl,
            String apiKey,
            List<String> maskedHeaders,
            List<String> excludePaths,
            List<String> excludeMethods,
            boolean ignoreOptionsRequests,
            RestTemplate restTemplate,
            Executor dispatchExecutor,
            int timeoutMs,
            int maxStackFrames,
            DispatchMode dispatchMode,
            int slowThresholdMs,
            boolean includeRequestIp
    ) {
        this.enabled = enabled;
        this.serverUrl = serverUrl;
        this.apiKey = apiKey;
        this.timeoutMs = (timeoutMs > 0) ? timeoutMs : 3000;
        this.maxStackFrames = (maxStackFrames > 0) ? maxStackFrames : DEFAULT_MAX_STACK_FRAMES;
        this.dispatchExecutor = dispatchExecutor;
        this.dispatchMode = (dispatchMode != null) ? dispatchMode : DispatchMode.ERRORS_AND_SLOW;
        this.slowThresholdMs = (slowThresholdMs > 0) ? slowThresholdMs : 3000;
        this.includeRequestIp = includeRequestIp;
        this.ignoreOptionsRequests = ignoreOptionsRequests;
        this.restTemplate = (restTemplate != null) ? restTemplate : new RestTemplate();

        if (this.restTemplate.getRequestFactory() instanceof SimpleClientHttpRequestFactory) {
            SimpleClientHttpRequestFactory factory = (SimpleClientHttpRequestFactory) this.restTemplate.getRequestFactory();
            factory.setConnectTimeout(this.timeoutMs);
            factory.setReadTimeout(this.timeoutMs);
        } else {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(this.timeoutMs);
            factory.setReadTimeout(this.timeoutMs);
            this.restTemplate.setRequestFactory(factory);
        }

        if (maskedHeaders == null) {
            this.maskedHeaders = Collections.emptySet();
        } else {
            Set<String> normalized = new HashSet<>();
            for (String header : maskedHeaders) {
                if (header != null && !header.trim().isEmpty()) {
                    normalized.add(header.trim().toLowerCase(Locale.ROOT));
                }
            }
            this.maskedHeaders = Collections.unmodifiableSet(normalized);
        }

        if (excludePaths == null) {
            this.excludePaths = Collections.emptyList();
        } else {
            List<String> normalizedPaths = new ArrayList<>();
            for (String path : excludePaths) {
                if (path != null && !path.trim().isEmpty()) {
                    normalizedPaths.add(path.trim());
                }
            }
            this.excludePaths = Collections.unmodifiableList(normalizedPaths);
        }

        if (excludeMethods == null) {
            this.excludeMethods = Collections.emptyList();
        } else {
            List<String> normalizedMethods = new ArrayList<>();
            for (String method : excludeMethods) {
                if (method != null && !method.trim().isEmpty()) {
                    normalizedMethods.add(method.trim().toUpperCase(Locale.ROOT));
                }
            }
            this.excludeMethods = Collections.unmodifiableList(normalizedMethods);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getSlowThresholdMs() {
        return slowThresholdMs;
    }

    public boolean isIncludeRequestIp() {
        return includeRequestIp;
    }

    public boolean isHeaderMasked(String headerName) {
        return headerName != null && maskedHeaders.contains(headerName.toLowerCase(Locale.ROOT));
    }

    public boolean isMethodExcluded(String method) {
        if (method == null) {
            return false;
        }
        String upperMethod = method.trim().toUpperCase(Locale.ROOT);
        if (ignoreOptionsRequests && "OPTIONS".equals(upperMethod)) {
            return true;
        }
        if (excludeMethods.isEmpty()) {
            return false;
        }
        return excludeMethods.contains(upperMethod);
    }

    public boolean isPathExcluded(String requestPath) {
        if (excludePaths.isEmpty()) {
            return false;
        }
        for (String excludePattern : excludePaths) {
            if (ANT_PATH_MATCHER.match(excludePattern, requestPath)) {
                return true;
            }
        }
        return false;
    }

    public boolean shouldDispatchPayload(boolean isError, boolean isSlow) {
        if (dispatchMode == DispatchMode.ERRORS_ONLY) {
            return isError;
        }
        if (dispatchMode == DispatchMode.ERRORS_AND_SLOW) {
            return isError || isSlow;
        }
        return true; // DispatchMode.ALL
    }

    public List<String> collectTags(boolean isSlow, boolean isDeprecated, int statusCode,
                                    long responseSizeBytes, List<String> annotationTags) {
        List<String> tags = new ArrayList<>();

        if (isDeprecated) tags.add("DEPRECATED_API");
        if (isSlow) tags.add("SLOW_REQUEST");
        if (responseSizeBytes >= LARGE_PAYLOAD_THRESHOLD) tags.add("HIGH_PAYLOAD_SIZE");
        if (statusCode >= 500) tags.add("SERVER_ERROR");
        else if (statusCode >= 400) tags.add("CLIENT_ERROR");

        if (annotationTags != null) {
            tags.addAll(annotationTags);
        }

        List<String> runtimeTags = LogDispatchContext.getTags();
        if (runtimeTags != null && !runtimeTags.isEmpty()) {
            tags.addAll(runtimeTags);
        }

        return tags.stream().distinct().collect(Collectors.toList());
    }

    public Map<String, Object> extractSystemHealth() {
        Map<String, Object> health = new HashMap<>();
        try {
            OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            double cpu = osBean.getProcessCpuLoad() * 100.0;
            health.put("cpuUsagePercent", Double.isNaN(cpu) || cpu < 0 ? 0.0 : Math.round(cpu * 10.0) / 10.0);
        } catch (Exception e) {
            health.put("cpuUsagePercent", 0.0);
        }

        try {
            Runtime runtime = Runtime.getRuntime();
            long max = runtime.maxMemory();
            long total = runtime.totalMemory();
            long free = runtime.freeMemory();
            long used = total - free;
            double mem = ((double) used / max) * 100.0;
            health.put("memoryUsagePercent", Math.round(mem * 10.0) / 10.0);
        } catch (Exception e) {
            health.put("memoryUsagePercent", 0.0);
        }

        return health;
    }

    public String formatBytes(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    public String formatDuration(long ms) {
        if (ms <= 0) return "0.00s";
        return String.format(Locale.ROOT, "%.2fs", ms / 1000.0);
    }

    public String formatStackTrace(Throwable exception) {
        StackTraceElement[] frames = exception.getStackTrace();
        int includedFrames = Math.min(frames.length, maxStackFrames);
        StringBuilder stackTrace = new StringBuilder();
        for (int i = 0; i < includedFrames; i++) {
            stackTrace.append(frames[i]).append("\n");
        }
        if (frames.length > includedFrames) {
            stackTrace.append("... ")
                    .append(frames.length - includedFrames)
                    .append(" more frames truncated\n");
        }
        return stackTrace.toString();
    }

    public String resolveSeverity(String customSeverity, boolean isError, int statusCode, boolean isControllerRequest) {
        if (!isBlank(customSeverity) && !LogSeverity.DEFAULT.name().equalsIgnoreCase(customSeverity)) {
            return customSeverity;
        }
        if (!isError) {
            return LogSeverity.SUCCESS.name();
        }
        if (statusCode == 401 || statusCode == 403) {
            return LogSeverity.SECURITY.name();
        }
        if (!isControllerRequest) {
            return LogSeverity.HTTP_FILTER_ERROR.name();
        }
        if (statusCode >= 500) {
            return LogSeverity.CRITICAL.name();
        }
        return LogSeverity.WARNING.name();
    }

    public String resolveHttpStatusReason(int statusCode) {
        HttpStatus httpStatus = HttpStatus.resolve(statusCode);
        return httpStatus != null ? httpStatus.getReasonPhrase() : "HTTP " + statusCode;
    }

    public String resolveFilterErrorType(int statusCode, String reasonPhrase) {
        if (!isBlank(reasonPhrase)) {
            return reasonPhrase.replaceAll("[^a-zA-Z0-9]", "");
        }
        return "FilterError_" + statusCode;
    }

    public String resolveFilterFeature(int statusCode) {
        if (statusCode == 401 || statusCode == 403) {
            return "FilterSecurity";
        } else if (statusCode == 404) {
            return "FilterRouting";
        } else if (statusCode >= 400 && statusCode < 500) {
            return "FilterValidation";
        } else if (statusCode >= 500) {
            return "FilterInfrastructure";
        }
        return "FilterSecurity/Routing";
    }

    public void pushSuccessAsync(
            String path, String method, String traceId, String spanId, String parentSpanId,
            String requestIp, boolean isDeprecated, int statusCode, String feature, String api, String function,
            long executionTimeMs, long responseSizeBytes, List<String> tags,
            Map<String, Object> inputInfo, List<String> executionLogs
    ) {
        dispatchAsync(() -> {
            try {
                String sizeFormatted = formatBytes(responseSizeBytes);
                String timeFormatted = formatDuration(executionTimeMs);
                String successMessage = ("Controller".equals(feature) || "handleRequest".equals(function))
                        ? "Successfully processed " + method + " " + path + " in " + timeFormatted + " (" + sizeFormatted + ")."
                        : "Successfully executed " + method + " " + feature + "." + function + " in " + timeFormatted + " (" + sizeFormatted + ").";

                LogDispatchPayload payload = new LogDispatchPayload(
                        Instant.now().toString(),
                        traceId,
                        spanId,
                        parentSpanId,
                        LogDispatchVersion.getSdkVersion(),
                        LogDispatchVersion.SDK_LANGUAGE,
                        requestIp,
                        false,
                        isDeprecated,
                        "SUCCESS",
                        tags,
                        statusCode,
                        "SUCCESS",
                        successMessage,
                        path,
                        feature,
                        api,
                        method,
                        function,
                        "N/A",
                        executionTimeMs,
                        responseSizeBytes,
                        null,
                        extractSystemHealth(),
                        inputInfo,
                        executionLogs
                );

                sendPayload(payload);
            } catch (Exception e) {
                log.warn("[LogDispatch] Failed to push success telemetry: {}", e.getMessage());
            }
        });
    }

    public void pushFilterErrorAsync(
            String path, String method, String customSeverity, String traceId, String spanId, String parentSpanId,
            String requestIp, boolean isDeprecated, int statusCode, long executionTimeMs,
            long responseSizeBytes, List<String> tags, Map<String, Object> inputInfo,
            List<String> executionLogs, Throwable filterEx
    ) {
        dispatchAsync(() -> {
            try {
                String severity = resolveSeverity(customSeverity, true, statusCode, false);

                String errorType;
                String errorMessage;
                String stackTrace;
                String feature;
                String function = method + " " + path;

                if (filterEx != null) {
                    errorType = filterEx.getClass().getSimpleName();
                    errorMessage = !isBlank(filterEx.getMessage())
                            ? filterEx.getMessage()
                            : "Filter error: " + errorType;
                    stackTrace = formatStackTrace(filterEx);
                    feature = "Filter/" + errorType;
                } else {
                    String reasonPhrase = resolveHttpStatusReason(statusCode);
                    errorType = resolveFilterErrorType(statusCode, reasonPhrase);
                    errorMessage = "Request failed with HTTP status " + statusCode + " (" + reasonPhrase + ") at filter level.";
                    stackTrace = "No Java exception captured in FilterChain (HTTP " + statusCode + ").";
                    feature = resolveFilterFeature(statusCode);
                }

                LogDispatchPayload payload = new LogDispatchPayload(
                        Instant.now().toString(),
                        traceId,
                        spanId,
                        parentSpanId,
                        LogDispatchVersion.getSdkVersion(),
                        LogDispatchVersion.SDK_LANGUAGE,
                        requestIp,
                        true,
                        isDeprecated,
                        severity,
                        tags,
                        statusCode,
                        errorType,
                        errorMessage,
                        path,
                        feature,
                        path,
                        method,
                        function,
                        stackTrace,
                        executionTimeMs,
                        responseSizeBytes,
                        null,
                        extractSystemHealth(),
                        inputInfo,
                        executionLogs
                );

                sendPayload(payload);
            } catch (Exception e) {
                log.warn("[LogDispatch] Failed to push filter error: {}", e.getMessage());
            }
        });
    }

    public void pushTelemetryAsync(
            String path, String method, String customSeverity, String traceId, String spanId, String parentSpanId,
            String requestIp, boolean isError, boolean isDeprecated, int statusCode, String errorType,
            String errorMessage, String stackTrace, String feature, String api, String function,
            long executionTimeMs, long responseSizeBytes, List<String> tags,
            Map<String, Object> inputInfo, List<String> executionLogs, boolean isControllerRequest
    ) {
        dispatchAsync(() -> {
            try {
                String severity = resolveSeverity(customSeverity, isError, statusCode, isControllerRequest);

                LogDispatchPayload payload = new LogDispatchPayload(
                        Instant.now().toString(),
                        traceId,
                        spanId,
                        parentSpanId,
                        LogDispatchVersion.getSdkVersion(),
                        LogDispatchVersion.SDK_LANGUAGE,
                        requestIp,
                        isError,
                        isDeprecated,
                        severity,
                        tags,
                        statusCode,
                        errorType,
                        errorMessage,
                        path,
                        feature,
                        api,
                        method,
                        function,
                        stackTrace,
                        executionTimeMs,
                        responseSizeBytes,
                        null,
                        extractSystemHealth(),
                        inputInfo,
                        executionLogs
                );

                sendPayload(payload);
            } catch (Exception e) {
                log.warn("[LogDispatch] Failed to push telemetry: {}", e.getMessage());
            }
        });
    }

    private void dispatchAsync(Runnable task) {
        if (dispatchExecutor == null) {
            CompletableFuture.runAsync(task);
        } else {
            CompletableFuture.runAsync(task, dispatchExecutor);
        }
    }

    private void sendPayload(LogDispatchPayload payload) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-API-KEY", apiKey);
        headers.set("X-LogDispatch-Version", LogDispatchVersion.getSdkVersion());
        headers.set("X-LogDispatch-Language", LogDispatchVersion.SDK_LANGUAGE);

        HttpEntity<LogDispatchPayload> entity = new HttpEntity<>(payload, headers);
        restTemplate.postForEntity(serverUrl, entity, String.class);
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
