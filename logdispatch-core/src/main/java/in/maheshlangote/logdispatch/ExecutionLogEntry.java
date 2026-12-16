package in.maheshlangote.logdispatch;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

/**
 * Represents a single captured application log event (e.g. log.debug, log.info, log.warn, log.error).
 */
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.NONE,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE
)
public final class ExecutionLogEntry {

    private final String timestamp;
    private final String level;
    private final String loggerName;
    private final String threadName;
    private final String message;
    private final String throwable;

    @JsonCreator
    public ExecutionLogEntry(
            @JsonProperty("timestamp") String timestamp,
            @JsonProperty("level") String level,
            @JsonProperty("loggerName") String loggerName,
            @JsonProperty("threadName") String threadName,
            @JsonProperty("message") String message,
            @JsonProperty("throwable") String throwable
    ) {
        this.timestamp = timestamp;
        this.level = level;
        this.loggerName = loggerName;
        this.threadName = threadName;
        this.message = message;
        this.throwable = throwable;
    }

    @JsonProperty("timestamp")
    public String timestamp() {
        return timestamp;
    }

    @JsonProperty("level")
    public String level() {
        return level;
    }

    @JsonProperty("loggerName")
    public String loggerName() {
        return loggerName;
    }

    @JsonProperty("threadName")
    public String threadName() {
        return threadName;
    }

    @JsonProperty("message")
    public String message() {
        return message;
    }

    @JsonProperty("throwable")
    public String throwable() {
        return throwable;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ExecutionLogEntry)) return false;
        ExecutionLogEntry that = (ExecutionLogEntry) o;
        return Objects.equals(timestamp, that.timestamp)
                && Objects.equals(level, that.level)
                && Objects.equals(loggerName, that.loggerName)
                && Objects.equals(threadName, that.threadName)
                && Objects.equals(message, that.message)
                && Objects.equals(throwable, that.throwable);
    }

    @Override
    public int hashCode() {
        return Objects.hash(timestamp, level, loggerName, threadName, message, throwable);
    }

    @Override
    public String toString() {
        return "ExecutionLogEntry[" +
                "timestamp=" + timestamp +
                ", level=" + level +
                ", loggerName=" + loggerName +
                ", threadName=" + threadName +
                ", message=" + message +
                ", throwable=" + throwable +
                ']';
    }
}
