package in.maheshlangote.logdispatch;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("LogDispatchPayload Serialization Tests")
class LogDispatchPayloadTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Should serialize isError and isDeprecated with exact JSON field names")
    void shouldPreserveExactJsonFieldNames() throws Exception {
        LogDispatchPayload payload = new LogDispatchPayload(
                "2026-12-16T10:00:00Z",
                "trace-1",
                "span-1",
                null,
                "1.3.3",
                "java",
                "127.0.0.1",
                true,
                true,
                "CRITICAL",
                Collections.singletonList("SERVER_ERROR"),
                500,
                "RuntimeException",
                "Boom",
                "/api/fail",
                "TestController",
                "/api/fail",
                "GET",
                "fail",
                "trace",
                42L,
                128L,
                null,
                Collections.singletonMap("cpuUsagePercent", 10.0),
                Collections.emptyMap(),
                Collections.singletonList("log line")
        );

        String json = objectMapper.writeValueAsString(payload);
        Map<String, Object> map = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});

        assertThat(map).containsEntry("isError", true);
        assertThat(map).containsEntry("isDeprecated", true);
        assertThat(map).containsEntry("statusCode", 500);
        assertThat(map).containsEntry("sdkLanguage", "java");
        assertThat(map).doesNotContainKey("error");
        assertThat(map).doesNotContainKey("deprecated");

        LogDispatchPayload roundTripped = objectMapper.readValue(json, LogDispatchPayload.class);
        assertThat(roundTripped).isEqualTo(payload);
    }
}
