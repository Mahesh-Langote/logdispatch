package in.maheshlangote.logdispatch;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Represents the JSON payload dispatched to the centralized APM server.
 */
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.NONE,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE
)
public final class LogDispatchPayload {

    private final String timestamp;
    private final String traceId;
    private final String spanId;
    private final String parentSpanId;
    private final String sdkVersion;
    private final String sdkLanguage;
    private final String requestIp;
    private final boolean isError;
    private final boolean isDeprecated;
    private final String severity;
    private final List<String> tags;
    private final int statusCode;
    private final String errorType;
    private final String errorMessage;
    private final String errorPath;
    private final String affectedFeature;
    private final String affectedAPI;
    private final String apiType;
    private final String affectedFunction;
    private final String stackTrace;
    private final long executionTimeMs;
    private final long responseSizeBytes;
    private final Map<String, Object> performanceBreakdown;
    private final Map<String, Object> systemHealth;
    private final Map<String, Object> inputInformation;
    private final List<String> executionLogs;

    @JsonCreator
    public LogDispatchPayload(
            @JsonProperty("timestamp") String timestamp,
            @JsonProperty("traceId") String traceId,
            @JsonProperty("spanId") String spanId,
            @JsonProperty("parentSpanId") String parentSpanId,
            @JsonProperty("sdkVersion") String sdkVersion,
            @JsonProperty("sdkLanguage") String sdkLanguage,
            @JsonProperty("requestIp") String requestIp,
            @JsonProperty("isError") boolean isError,
            @JsonProperty("isDeprecated") boolean isDeprecated,
            @JsonProperty("severity") String severity,
            @JsonProperty("tags") List<String> tags,
            @JsonProperty("statusCode") int statusCode,
            @JsonProperty("errorType") String errorType,
            @JsonProperty("errorMessage") String errorMessage,
            @JsonProperty("errorPath") String errorPath,
            @JsonProperty("affectedFeature") String affectedFeature,
            @JsonProperty("affectedAPI") String affectedAPI,
            @JsonProperty("apiType") String apiType,
            @JsonProperty("affectedFunction") String affectedFunction,
            @JsonProperty("stackTrace") String stackTrace,
            @JsonProperty("executionTimeMs") long executionTimeMs,
            @JsonProperty("responseSizeBytes") long responseSizeBytes,
            @JsonProperty("performanceBreakdown") Map<String, Object> performanceBreakdown,
            @JsonProperty("systemHealth") Map<String, Object> systemHealth,
            @JsonProperty("inputInformation") Map<String, Object> inputInformation,
            @JsonProperty("executionLogs") List<String> executionLogs
    ) {
        this.timestamp = timestamp;
        this.traceId = traceId;
        this.spanId = spanId;
        this.parentSpanId = parentSpanId;
        this.sdkVersion = sdkVersion;
        this.sdkLanguage = sdkLanguage;
        this.requestIp = requestIp;
        this.isError = isError;
        this.isDeprecated = isDeprecated;
        this.severity = severity;
        this.tags = tags;
        this.statusCode = statusCode;
        this.errorType = errorType;
        this.errorMessage = errorMessage;
        this.errorPath = errorPath;
        this.affectedFeature = affectedFeature;
        this.affectedAPI = affectedAPI;
        this.apiType = apiType;
        this.affectedFunction = affectedFunction;
        this.stackTrace = stackTrace;
        this.executionTimeMs = executionTimeMs;
        this.responseSizeBytes = responseSizeBytes;
        this.performanceBreakdown = performanceBreakdown;
        this.systemHealth = systemHealth;
        this.inputInformation = inputInformation;
        this.executionLogs = executionLogs;
    }

    /**
     * Backward-compatible constructor for 13-argument calls.
     */
    public LogDispatchPayload(
            String timestamp,
            String errorType,
            int statusCode,
            String errorMessage,
            String errorPath,
            String affectedFeature,
            String affectedAPI,
            String apiType,
            String affectedFunction,
            String stackTrace,
            String severity,
            Map<String, Object> inputInformation,
            List<String> executionLogs
    ) {
        this(
                timestamp,
                null,
                null,
                null,
                LogDispatchVersion.getSdkVersion(),
                LogDispatchVersion.SDK_LANGUAGE,
                null,
                statusCode >= 400,
                false,
                severity,
                Collections.emptyList(),
                statusCode,
                errorType,
                errorMessage,
                errorPath,
                affectedFeature,
                affectedAPI,
                apiType,
                affectedFunction,
                stackTrace,
                0L,
                0L,
                null,
                null,
                inputInformation,
                executionLogs
        );
    }

    /**
     * Backward-compatible constructor for 12-argument calls.
     */
    public LogDispatchPayload(
            String timestamp,
            String errorType,
            int statusCode,
            String errorMessage,
            String errorPath,
            String affectedFeature,
            String affectedAPI,
            String apiType,
            String affectedFunction,
            String stackTrace,
            String severity,
            Map<String, Object> inputInformation
    ) {
        this(
                timestamp,
                errorType,
                statusCode,
                errorMessage,
                errorPath,
                affectedFeature,
                affectedAPI,
                apiType,
                affectedFunction,
                stackTrace,
                severity,
                inputInformation,
                Collections.emptyList()
        );
    }

    @JsonProperty("timestamp")
    public String timestamp() {
        return timestamp;
    }

    @JsonProperty("traceId")
    public String traceId() {
        return traceId;
    }

    @JsonProperty("spanId")
    public String spanId() {
        return spanId;
    }

    @JsonProperty("parentSpanId")
    public String parentSpanId() {
        return parentSpanId;
    }

    @JsonProperty("sdkVersion")
    public String sdkVersion() {
        return sdkVersion;
    }

    @JsonProperty("sdkLanguage")
    public String sdkLanguage() {
        return sdkLanguage;
    }

    @JsonProperty("requestIp")
    public String requestIp() {
        return requestIp;
    }

    @JsonProperty("isError")
    public boolean isError() {
        return isError;
    }

    @JsonProperty("isDeprecated")
    public boolean isDeprecated() {
        return isDeprecated;
    }

    @JsonProperty("severity")
    public String severity() {
        return severity;
    }

    @JsonProperty("tags")
    public List<String> tags() {
        return tags;
    }

    @JsonProperty("statusCode")
    public int statusCode() {
        return statusCode;
    }

    @JsonProperty("errorType")
    public String errorType() {
        return errorType;
    }

    @JsonProperty("errorMessage")
    public String errorMessage() {
        return errorMessage;
    }

    @JsonProperty("errorPath")
    public String errorPath() {
        return errorPath;
    }

    @JsonProperty("affectedFeature")
    public String affectedFeature() {
        return affectedFeature;
    }

    @JsonProperty("affectedAPI")
    public String affectedAPI() {
        return affectedAPI;
    }

    @JsonProperty("apiType")
    public String apiType() {
        return apiType;
    }

    @JsonProperty("affectedFunction")
    public String affectedFunction() {
        return affectedFunction;
    }

    @JsonProperty("stackTrace")
    public String stackTrace() {
        return stackTrace;
    }

    @JsonProperty("executionTimeMs")
    public long executionTimeMs() {
        return executionTimeMs;
    }

    @JsonProperty("responseSizeBytes")
    public long responseSizeBytes() {
        return responseSizeBytes;
    }

    @JsonProperty("performanceBreakdown")
    public Map<String, Object> performanceBreakdown() {
        return performanceBreakdown;
    }

    @JsonProperty("systemHealth")
    public Map<String, Object> systemHealth() {
        return systemHealth;
    }

    @JsonProperty("inputInformation")
    public Map<String, Object> inputInformation() {
        return inputInformation;
    }

    @JsonProperty("executionLogs")
    public List<String> executionLogs() {
        return executionLogs;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LogDispatchPayload)) return false;
        LogDispatchPayload that = (LogDispatchPayload) o;
        return isError == that.isError
                && isDeprecated == that.isDeprecated
                && statusCode == that.statusCode
                && executionTimeMs == that.executionTimeMs
                && responseSizeBytes == that.responseSizeBytes
                && Objects.equals(timestamp, that.timestamp)
                && Objects.equals(traceId, that.traceId)
                && Objects.equals(spanId, that.spanId)
                && Objects.equals(parentSpanId, that.parentSpanId)
                && Objects.equals(sdkVersion, that.sdkVersion)
                && Objects.equals(sdkLanguage, that.sdkLanguage)
                && Objects.equals(requestIp, that.requestIp)
                && Objects.equals(severity, that.severity)
                && Objects.equals(tags, that.tags)
                && Objects.equals(errorType, that.errorType)
                && Objects.equals(errorMessage, that.errorMessage)
                && Objects.equals(errorPath, that.errorPath)
                && Objects.equals(affectedFeature, that.affectedFeature)
                && Objects.equals(affectedAPI, that.affectedAPI)
                && Objects.equals(apiType, that.apiType)
                && Objects.equals(affectedFunction, that.affectedFunction)
                && Objects.equals(stackTrace, that.stackTrace)
                && Objects.equals(performanceBreakdown, that.performanceBreakdown)
                && Objects.equals(systemHealth, that.systemHealth)
                && Objects.equals(inputInformation, that.inputInformation)
                && Objects.equals(executionLogs, that.executionLogs);
    }

    @Override
    public int hashCode() {
        return Objects.hash(timestamp, traceId, spanId, parentSpanId, sdkVersion, sdkLanguage, requestIp,
                isError, isDeprecated, severity, tags, statusCode, errorType, errorMessage, errorPath,
                affectedFeature, affectedAPI, apiType, affectedFunction, stackTrace, executionTimeMs,
                responseSizeBytes, performanceBreakdown, systemHealth, inputInformation, executionLogs);
    }

    @Override
    public String toString() {
        return "LogDispatchPayload[" +
                "timestamp=" + timestamp +
                ", traceId=" + traceId +
                ", spanId=" + spanId +
                ", parentSpanId=" + parentSpanId +
                ", sdkVersion=" + sdkVersion +
                ", sdkLanguage=" + sdkLanguage +
                ", requestIp=" + requestIp +
                ", isError=" + isError +
                ", isDeprecated=" + isDeprecated +
                ", severity=" + severity +
                ", tags=" + tags +
                ", statusCode=" + statusCode +
                ", errorType=" + errorType +
                ", errorMessage=" + errorMessage +
                ", errorPath=" + errorPath +
                ", affectedFeature=" + affectedFeature +
                ", affectedAPI=" + affectedAPI +
                ", apiType=" + apiType +
                ", affectedFunction=" + affectedFunction +
                ", stackTrace=" + stackTrace +
                ", executionTimeMs=" + executionTimeMs +
                ", responseSizeBytes=" + responseSizeBytes +
                ", performanceBreakdown=" + performanceBreakdown +
                ", systemHealth=" + systemHealth +
                ", inputInformation=" + inputInformation +
                ", executionLogs=" + executionLogs +
                ']';
    }
}
