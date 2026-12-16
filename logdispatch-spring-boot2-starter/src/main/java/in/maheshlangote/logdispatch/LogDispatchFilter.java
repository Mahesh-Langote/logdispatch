package in.maheshlangote.logdispatch;

import in.maheshlangote.logdispatch.config.DispatchMode;
import in.maheshlangote.logdispatch.core.LogDispatchTelemetrySupport;
import org.slf4j.MDC;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.util.ContentCachingRequestWrapper;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * Filter that captures HTTP request telemetry, errors, and performance metrics
 * and dispatches them asynchronously to the centralized APM server (Java 8 / javax.servlet).
 */
public class LogDispatchFilter extends OncePerRequestFilter {

    private final LogDispatchTelemetrySupport support;

    public LogDispatchFilter(String serverUrl, String apiKey, List<String> maskedHeaders, List<String> excludePaths, int timeoutMs) {
        this(true, serverUrl, apiKey, maskedHeaders, excludePaths, timeoutMs, LogDispatchTelemetrySupport.DEFAULT_MAX_STACK_FRAMES);
    }

    public LogDispatchFilter(boolean enabled, String serverUrl, String apiKey, List<String> maskedHeaders,
            List<String> excludePaths, int timeoutMs) {
        this(enabled, serverUrl, apiKey, maskedHeaders, excludePaths, timeoutMs, LogDispatchTelemetrySupport.DEFAULT_MAX_STACK_FRAMES);
    }

    public LogDispatchFilter(boolean enabled, String serverUrl, String apiKey, List<String> maskedHeaders,
            List<String> excludePaths, int timeoutMs, int maxStackFrames) {
        this(enabled, serverUrl, apiKey, maskedHeaders, excludePaths, new RestTemplate(), null, timeoutMs,
                maxStackFrames, DispatchMode.ERRORS_AND_SLOW, 3000, true);
    }

    public LogDispatchFilter(boolean enabled, String serverUrl, String apiKey, List<String> maskedHeaders,
            List<String> excludePaths, RestTemplate restTemplate, Executor dispatchExecutor, int timeoutMs,
            int maxStackFrames) {
        this(enabled, serverUrl, apiKey, maskedHeaders, excludePaths, restTemplate, dispatchExecutor, timeoutMs,
                maxStackFrames, DispatchMode.ERRORS_AND_SLOW, 3000, true);
    }

    public LogDispatchFilter(boolean enabled, String serverUrl, String apiKey, List<String> maskedHeaders,
            List<String> excludePaths, RestTemplate restTemplate, Executor dispatchExecutor, int timeoutMs,
            int maxStackFrames, String dispatchMode, int slowThresholdMs, boolean includeRequestIp) {
        this(enabled, serverUrl, apiKey, maskedHeaders, excludePaths, restTemplate, dispatchExecutor, timeoutMs,
                maxStackFrames, DispatchMode.fromValue(dispatchMode), slowThresholdMs, includeRequestIp);
    }

    public LogDispatchFilter(boolean enabled, String serverUrl, String apiKey, List<String> maskedHeaders,
            List<String> excludePaths, RestTemplate restTemplate, Executor dispatchExecutor, int timeoutMs,
            int maxStackFrames, DispatchMode dispatchMode, int slowThresholdMs, boolean includeRequestIp) {
        this(enabled, serverUrl, apiKey, maskedHeaders, excludePaths, Collections.singletonList("OPTIONS"), true, restTemplate,
                dispatchExecutor, timeoutMs, maxStackFrames, dispatchMode, slowThresholdMs, includeRequestIp);
    }

    public LogDispatchFilter(boolean enabled, String serverUrl, String apiKey, List<String> maskedHeaders,
            List<String> excludePaths, List<String> excludeMethods, boolean ignoreOptionsRequests,
            RestTemplate restTemplate, Executor dispatchExecutor, int timeoutMs, int maxStackFrames,
            DispatchMode dispatchMode, int slowThresholdMs, boolean includeRequestIp) {
        this.support = new LogDispatchTelemetrySupport(
                enabled, serverUrl, apiKey, maskedHeaders, excludePaths, excludeMethods, ignoreOptionsRequests,
                restTemplate, dispatchExecutor, timeoutMs, maxStackFrames, dispatchMode, slowThresholdMs, includeRequestIp
        );
    }

    LogDispatchFilter(String serverUrl, String apiKey, List<String> maskedHeaders, List<String> excludePaths,
                      RestTemplate restTemplate, Executor dispatchExecutor, int timeoutMs) {
        this(true, serverUrl, apiKey, maskedHeaders, excludePaths, restTemplate, dispatchExecutor, timeoutMs,
                LogDispatchTelemetrySupport.DEFAULT_MAX_STACK_FRAMES, DispatchMode.ERRORS_AND_SLOW, 3000, true);
    }

    LogDispatchFilter(boolean enabled, String serverUrl, String apiKey, List<String> maskedHeaders,
            List<String> excludePaths, RestTemplate restTemplate, Executor dispatchExecutor, int timeoutMs) {
        this(enabled, serverUrl, apiKey, maskedHeaders, excludePaths, restTemplate, dispatchExecutor, timeoutMs,
                LogDispatchTelemetrySupport.DEFAULT_MAX_STACK_FRAMES, DispatchMode.ERRORS_AND_SLOW, 3000, true);
    }

    private boolean shouldWrapRequest(HttpServletRequest request) {
        if ("GET".equalsIgnoreCase(request.getMethod()) && request.getContentLength() <= 0) {
            return false;
        }
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            return false;
        }
        int contentLength = request.getContentLength();
        return contentLength <= LogDispatchTelemetrySupport.MAX_PAYLOAD_SIZE;
    }

    private String extractRequestIp(HttpServletRequest request) {
        if (!support.isIncludeRequestIp()) {
            return "MASKED";
        }
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (!LogDispatchTelemetrySupport.isBlank(xForwardedFor)) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!support.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }

        if (support.isMethodExcluded(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String requestPath = request.getRequestURI();
        if (support.isPathExcluded(requestPath)) {
            filterChain.doFilter(request, response);
            return;
        }

        String traceId = getOrGenerateHeader(request, "X-Trace-Id", "X-Request-Id");
        String parentSpanId = request.getHeader("X-Span-Id");
        String spanId = UUID.randomUUID().toString();

        LogDispatchContext.setTraceId(traceId);
        LogDispatchContext.setSpanId(spanId);
        if (parentSpanId != null) {
            LogDispatchContext.setParentSpanId(parentSpanId);
        }

        MDC.put("traceId", traceId);
        MDC.put("spanId", spanId);
        response.setHeader("X-Trace-Id", traceId);

        HttpServletRequest requestToUse = request;
        if (shouldWrapRequest(request)) {
            requestToUse = new ContentCachingRequestWrapper(request);
        }

        ByteCountingResponseWrapper responseToUse = new ByteCountingResponseWrapper(response);

        long startTime = System.currentTimeMillis();
        Throwable unhandledException = null;

        try {
            LogDispatchLogBuffer.init(traceId);
            filterChain.doFilter(requestToUse, responseToUse);
        } catch (Exception ex) {
            unhandledException = ex;
            throw ex;
        } finally {
            long executionTimeMs = System.currentTimeMillis() - startTime;
            long responseSizeBytes = responseToUse.getByteCount();

            try {
                Boolean isIgnored = (Boolean) requestToUse.getAttribute("logdispatch.ignored");
                if (!Boolean.TRUE.equals(isIgnored)) {
                    int status = responseToUse.getStatus();
                    if (unhandledException != null) {
                        status = 500;
                    }

                    boolean isError = (status >= 400);
                    boolean isSlow = executionTimeMs >= support.getSlowThresholdMs();

                    if (support.shouldDispatchPayload(isError, isSlow)) {
                        String requestIp = extractRequestIp(requestToUse);
                        Map<String, Object> inputInfo = extractInputInformation(requestToUse);
                        List<String> executionLogs = LogDispatchLogBuffer.getLogs();

                        String path = requestToUse.getRequestURI();
                        String method = requestToUse.getMethod();
                        String customSeverity = (String) requestToUse.getAttribute("logdispatch.severity");

                        Throwable aspectEx = (Throwable) requestToUse.getAttribute("logdispatch.exception");
                        Throwable actualEx = unhandledException != null ? unhandledException : aspectEx;

                        Boolean isDeprecatedAttr = (Boolean) requestToUse.getAttribute("logdispatch.isDeprecated");
                        boolean isDeprecated = Boolean.TRUE.equals(isDeprecatedAttr);

                        @SuppressWarnings("unchecked")
                        List<String> annotationTags = (List<String>) requestToUse.getAttribute("logdispatch.tags");
                        List<String> mergedTags = support.collectTags(isSlow, isDeprecated, status, responseSizeBytes, annotationTags);

                        boolean isController = isControllerRequest(requestToUse);

                        if (actualEx != null) {
                            String feature = (String) requestToUse.getAttribute("logdispatch.feature");
                            String api = (String) requestToUse.getAttribute("logdispatch.api");
                            String function = (String) requestToUse.getAttribute("logdispatch.function");

                            if (feature == null) {
                                feature = isController ? actualEx.getClass().getSimpleName() : "Filter/" + actualEx.getClass().getSimpleName();
                            }
                            if (api == null) api = path;
                            if (function == null) function = isController ? "UNKNOWN" : method + " " + path;

                            support.pushTelemetryAsync(path, method, customSeverity, traceId, spanId, parentSpanId, requestIp, isError, isDeprecated, status,
                                    actualEx.getClass().getSimpleName(), actualEx.getMessage(), support.formatStackTrace(actualEx),
                                    feature, api, function, executionTimeMs, responseSizeBytes, mergedTags, inputInfo, executionLogs, isController);
                        } else if (isError) {
                            Throwable filterEx = extractFilterException(requestToUse);
                            support.pushFilterErrorAsync(path, method, customSeverity, traceId, spanId, parentSpanId, requestIp, isDeprecated, status,
                                    executionTimeMs, responseSizeBytes, mergedTags, inputInfo, executionLogs, filterEx);
                        } else {
                            String feature = resolveFeature(requestToUse, "Controller");
                            String api = (String) requestToUse.getAttribute("logdispatch.api");
                            String function = resolveFunction(requestToUse, "handleRequest");

                            if (api == null) api = path;

                            support.pushSuccessAsync(path, method, traceId, spanId, parentSpanId, requestIp, isDeprecated, status,
                                    feature, api, function, executionTimeMs, responseSizeBytes, mergedTags, inputInfo, executionLogs);
                        }
                    }
                }
            } finally {
                LogDispatchLogBuffer.clear();
                LogDispatchContext.clear();
                MDC.remove("traceId");
                MDC.remove("spanId");
            }
        }
    }

    private String resolveFeature(HttpServletRequest request, String defaultFallback) {
        String feature = (String) request.getAttribute("logdispatch.feature");
        if (!LogDispatchTelemetrySupport.isBlank(feature)) {
            return feature;
        }
        Object handler = request.getAttribute("org.springframework.web.servlet.HandlerMapping.bestMatchingHandler");
        if (handler instanceof HandlerMethod) {
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            return handlerMethod.getBeanType().getSimpleName();
        }
        return defaultFallback;
    }

    private String resolveFunction(HttpServletRequest request, String defaultFallback) {
        String function = (String) request.getAttribute("logdispatch.function");
        if (!LogDispatchTelemetrySupport.isBlank(function)) {
            return function;
        }
        Object handler = request.getAttribute("org.springframework.web.servlet.HandlerMapping.bestMatchingHandler");
        if (handler instanceof HandlerMethod) {
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            return handlerMethod.getMethod().getName();
        }
        return defaultFallback;
    }

    private String getOrGenerateHeader(HttpServletRequest request, String... headerNames) {
        for (String name : headerNames) {
            String val = request.getHeader(name);
            if (!LogDispatchTelemetrySupport.isBlank(val)) {
                return val.trim();
            }
        }
        return UUID.randomUUID().toString();
    }

    private Throwable extractFilterException(HttpServletRequest request) {
        Object secEx = request.getAttribute("SPRING_SECURITY_LAST_EXCEPTION");
        if (secEx instanceof Throwable) return (Throwable) secEx;

        Object jakartaEx = request.getAttribute("jakarta.servlet.error.exception");
        if (jakartaEx instanceof Throwable) return (Throwable) jakartaEx;

        Object javaxEx = request.getAttribute("javax.servlet.error.exception");
        if (javaxEx instanceof Throwable) return (Throwable) javaxEx;

        return null;
    }

    private boolean isControllerRequest(HttpServletRequest request) {
        Object handler = request.getAttribute("org.springframework.web.servlet.HandlerMapping.bestMatchingHandler");
        return handler instanceof HandlerMethod;
    }

    private Map<String, Object> extractInputInformation(HttpServletRequest request) {
        Map<String, Object> inputInfo = new HashMap<>();

        inputInfo.put("queryString", request.getQueryString());

        Map<String, String[]> parameterMap = request.getParameterMap();
        if (parameterMap != null && !parameterMap.isEmpty()) {
            inputInfo.put("parameters", new HashMap<>(parameterMap));
        }

        Map<String, String> headers = new HashMap<>();
        Enumeration<String> headerNames = request.getHeaderNames();
        if (headerNames != null) {
            while (headerNames.hasMoreElements()) {
                String headerName = headerNames.nextElement();
                String value = support.isHeaderMasked(headerName) ? "********" : request.getHeader(headerName);
                headers.put(headerName, value);
            }
        }
        inputInfo.put("headers", headers);

        if (request instanceof ContentCachingRequestWrapper) {
            ContentCachingRequestWrapper wrapper = (ContentCachingRequestWrapper) request;
            byte[] buf = wrapper.getContentAsByteArray();
            if (buf.length > 0) {
                try {
                    String encoding = wrapper.getCharacterEncoding();
                    if (encoding == null) encoding = "UTF-8";
                    String body = new String(buf, 0, Math.min(buf.length, 10000), encoding);
                    inputInfo.put("body", body);
                } catch (Exception e) {
                    inputInfo.put("body", "[Error reading request body]");
                }
            }
        }

        return inputInfo;
    }
}
