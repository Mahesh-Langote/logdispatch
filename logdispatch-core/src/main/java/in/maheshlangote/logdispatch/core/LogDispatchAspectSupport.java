package in.maheshlangote.logdispatch.core;

import in.maheshlangote.logdispatch.annotation.LogDispatch;
import in.maheshlangote.logdispatch.annotation.LogSeverity;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Servlet-agnostic helper for extracting {@link LogDispatch} and {@link Deprecated} metadata from AOP join points.
 */
public final class LogDispatchAspectSupport {

    private LogDispatchAspectSupport() {
        // Utility class
    }

    /**
     * Resolves LogDispatch metadata for a throwing join point.
     *
     * @param joinPoint the AspectJ join point
     * @param defaultApi fallback API string (typically the request URI)
     * @return resolved metadata
     */
    public static AspectMetadata resolve(JoinPoint joinPoint, String defaultApi) {
        String feature = joinPoint.getSignature().getDeclaringType().getSimpleName();
        String function = joinPoint.getSignature().getName();
        String api = defaultApi;
        String severity = null;
        List<String> annotationTags = new ArrayList<>();
        boolean isDeprecated = false;
        boolean ignored = false;

        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            Class<?> declaringClass = joinPoint.getTarget().getClass();

            LogDispatch annotation = method.getAnnotation(LogDispatch.class);
            if (annotation == null) {
                annotation = declaringClass.getAnnotation(LogDispatch.class);
            }

            if (annotation != null && !annotation.enabled()) {
                ignored = true;
                return new AspectMetadata(true, feature, api, function, null, false, annotationTags);
            }

            if (method.isAnnotationPresent(Deprecated.class) || declaringClass.isAnnotationPresent(Deprecated.class)) {
                isDeprecated = true;
            }

            if (annotation != null) {
                if (!annotation.feature().isEmpty()) feature = annotation.feature();
                if (!annotation.api().isEmpty()) api = annotation.api();
                if (!annotation.function().isEmpty()) function = annotation.function();
                if (annotation.severity() != LogSeverity.DEFAULT) severity = annotation.severity().name();
                if (annotation.tags().length > 0) {
                    annotationTags.addAll(Arrays.asList(annotation.tags()));
                }
            }
        } catch (Exception ignoredEx) {
            // Best-effort reflection
        }

        return new AspectMetadata(ignored, feature, api, function, severity, isDeprecated, annotationTags);
    }

    /**
     * Extracted metadata from an intercepted method or controller class.
     */
    public static final class AspectMetadata {
        private final boolean ignored;
        private final String feature;
        private final String api;
        private final String function;
        private final String severity;
        private final boolean deprecated;
        private final List<String> tags;

        public AspectMetadata(boolean ignored, String feature, String api, String function,
                              String severity, boolean deprecated, List<String> tags) {
            this.ignored = ignored;
            this.feature = feature;
            this.api = api;
            this.function = function;
            this.severity = severity;
            this.deprecated = deprecated;
            this.tags = tags;
        }

        public boolean isIgnored() {
            return ignored;
        }

        public String getFeature() {
            return feature;
        }

        public String getApi() {
            return api;
        }

        public String getFunction() {
            return function;
        }

        public String getSeverity() {
            return severity;
        }

        public boolean isDeprecated() {
            return deprecated;
        }

        public List<String> getTags() {
            return tags;
        }
    }
}
