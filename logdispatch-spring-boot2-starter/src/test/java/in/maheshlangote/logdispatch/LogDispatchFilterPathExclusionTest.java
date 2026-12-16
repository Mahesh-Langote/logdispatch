package in.maheshlangote.logdispatch;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Path Exclusion Configuration Tests")
class LogDispatchFilterPathExclusionTest extends LogDispatchFilterBaseTest {

    @Test
    @DisplayName("Should completely ignore exact excluded paths")
    void shouldSkipApmForExactExcludedPath() throws Exception {
        filter = filterWith(java.util.Collections.singletonList("authorization"), java.util.Collections.singletonList("/health"));
        MockHttpServletRequest request = request("GET", "/health");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWithStatus(500));

        assertThat(response.getStatus()).isEqualTo(500);
        verifyNoApmDispatch();
    }

    @Test
    @DisplayName("Should completely ignore wildcard excluded paths")
    void shouldSkipApmForWildcardExcludedPath() throws Exception {
        filter = filterWith(java.util.Collections.singletonList("authorization"), java.util.Collections.singletonList("/actuator/**"));
        MockHttpServletRequest request = request("GET", "/actuator/metrics");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWithStatus(503));

        assertThat(response.getStatus()).isEqualTo(503);
        verifyNoApmDispatch();
    }

    @Test
    @DisplayName("Should process paths not matching the exclusion list")
    void shouldProcessNonExcludedPathNormally() throws Exception {
        filter = filterWith(java.util.Collections.singletonList("authorization"), java.util.Arrays.asList("/health", "/actuator/**"));
        MockHttpServletRequest request = request("GET", "/api/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWithStatus(500));

        Map<String, Object> payload = dispatchedPayload();
        assertThat(payload).containsEntry("errorPath", "/api/users");
    }

    @Test
    @DisplayName("Should process all paths if exclusion list is empty")
    void shouldProcessAllPathsWhenExcludeListIsEmpty() throws Exception {
        filter = filterWith(java.util.Collections.singletonList("authorization"), java.util.Collections.emptyList());
        MockHttpServletRequest request = request("GET", "/health");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWithStatus(500));

        Map<String, Object> payload = dispatchedPayload();
        assertThat(payload).containsEntry("errorPath", "/health");
    }

    @Test
    @DisplayName("Should ignore OPTIONS CORS preflight requests by default")
    void shouldIgnoreOptionsRequestsByDefault() throws Exception {
        filter = filterWith(java.util.Collections.singletonList("authorization"), java.util.Collections.emptyList());
        MockHttpServletRequest request = request("OPTIONS", "/api/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWithStatus(200));

        verifyNoApmDispatch();
    }

    @Test
    @DisplayName("Should allow capturing OPTIONS requests if ignoreOptionsRequests is false")
    void shouldCaptureOptionsRequestWhenIgnoreOptionsIsFalse() throws Exception {
        filter = new LogDispatchFilter(true, SERVER_URL, API_KEY, java.util.Collections.emptyList(), java.util.Collections.emptyList(), java.util.Collections.emptyList(), false, restTemplate, Runnable::run, 3000, 100, in.maheshlangote.logdispatch.config.DispatchMode.ALL, 1000, true);
        MockHttpServletRequest request = request("OPTIONS", "/api/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWithStatus(200));

        Map<String, Object> payload = dispatchedPayload();
        assertThat(payload).containsEntry("apiType", "OPTIONS");
    }

    @Test
    @DisplayName("Should ignore custom excluded HTTP methods")
    void shouldIgnoreCustomExcludedHttpMethods() throws Exception {
        filter = new LogDispatchFilter(true, SERVER_URL, API_KEY, java.util.Collections.emptyList(), java.util.Collections.emptyList(), java.util.Arrays.asList("HEAD", "TRACE"), true, restTemplate, Runnable::run, 3000, 100, in.maheshlangote.logdispatch.config.DispatchMode.ALL, 1000, true);
        MockHttpServletRequest request = request("HEAD", "/api/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWithStatus(500));

        verifyNoApmDispatch();
    }
}
