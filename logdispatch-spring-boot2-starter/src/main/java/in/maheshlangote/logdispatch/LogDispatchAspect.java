package in.maheshlangote.logdispatch;

import in.maheshlangote.logdispatch.core.LogDispatchAspectSupport;
import in.maheshlangote.logdispatch.core.LogDispatchAspectSupport.AspectMetadata;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * An aspect that intercepts unhandled exceptions in Spring Boot RestControllers
 * and non-HTTP background components (Java 8 / javax.servlet).
 */
@Aspect
public class LogDispatchAspect {

    private final boolean enabled;

    public LogDispatchAspect() {
        this(true);
    }

    public LogDispatchAspect(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Intercepts exceptions in RestControllers and custom @LogDispatch methods.
     *
     * @param joinPoint metadata about the execution point
     * @param ex the exception thrown
     */
    @AfterThrowing(
            pointcut = "within(@org.springframework.web.bind.annotation.RestController *) || within(@org.springframework.stereotype.Service *) || within(@org.springframework.stereotype.Repository *) || @annotation(in.maheshlangote.logdispatch.annotation.LogDispatch)",
            throwing = "ex"
    )
    public void handleControllerException(JoinPoint joinPoint, Throwable ex) {
        if (!enabled) {
            return;
        }

        String path = "UNKNOWN";
        ServletRequestAttributes attributes = null;
        try {
            attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                path = request.getRequestURI();
                request.setAttribute("logdispatch.handled", true);
            }
        } catch (Exception ignored) {}

        AspectMetadata metadata = LogDispatchAspectSupport.resolve(joinPoint, path);
        if (metadata.isIgnored()) {
            if (attributes != null) {
                try {
                    attributes.getRequest().setAttribute("logdispatch.ignored", true);
                } catch (Exception ignored) {}
            }
            return;
        }

        if (attributes != null) {
            try {
                HttpServletRequest request = attributes.getRequest();
                request.setAttribute("logdispatch.exception", ex);
                request.setAttribute("logdispatch.feature", metadata.getFeature());
                request.setAttribute("logdispatch.api", metadata.getApi());
                request.setAttribute("logdispatch.function", metadata.getFunction());
                request.setAttribute("logdispatch.isDeprecated", metadata.isDeprecated());
                if (metadata.getSeverity() != null) {
                    request.setAttribute("logdispatch.severity", metadata.getSeverity());
                }
                if (!metadata.getTags().isEmpty()) {
                    request.setAttribute("logdispatch.tags", metadata.getTags());
                }
            } catch (Exception ignored) {}
        }
    }
}
