package in.maheshlangote.logdispatch;

import in.maheshlangote.logdispatch.core.LogDispatchHealthSupport;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * A public controller that exposes the health and uptime of the application
 * to the LogDispatch APM Server (Java 8 / javax.servlet).
 */
@RestController
@RequestMapping("/logdispatch/health")
public class LogDispatchHealthController {

    private final LogDispatchHealthSupport healthSupport;

    /**
     * Initializes the health controller and records the startup time.
     */
    public LogDispatchHealthController() {
        this(true);
    }

    /**
     * Initializes the health controller and records the startup time.
     *
     * @param enabled whether LogDispatch health reporting should be active
     */
    public LogDispatchHealthController(boolean enabled) {
        this.healthSupport = new LogDispatchHealthSupport(enabled);
    }

    /**
     * Returns the health status and uptime of the application.
     * Enforces a rate limit of 60 requests per minute per IP.
     *
     * @param request the HTTP request, used to determine the client IP
     * @return a ResponseEntity containing the status, startup time, and uptime
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> healthCheck(HttpServletRequest request) {
        if (!healthSupport.isEnabled()) {
            return healthSupport.disabledResponse();
        }

        String clientIp = LogDispatchHealthSupport.resolveClientIp(
                request.getHeader("X-Forwarded-For"),
                request.getRemoteAddr()
        );
        return healthSupport.checkHealth(clientIp);
    }
}
