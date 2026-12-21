# Severity Standard & Developer Guide

This guide defines the standard severity levels used by **LogDispatch** so teams classify incidents consistently and keep APM alerts actionable.

---

## Severity Standard for Developers

All values from [`LogSeverity`](logdispatch-core/src/main/java/in/maheshlangote/logdispatch/annotation/LogSeverity.java):

| Severity | When to use | Examples |
| :--- | :--- | :--- |
| `FATAL` | Catastrophic application failure causing total service outage, unrecoverable startup failure, or crash | Core service crash, out-of-memory failure, critical bootstrap failure, database cluster unreachable |
| `CRITICAL` | System failure or data-loss risk that needs immediate attention | Internal Server Error (HTTP 500), database down, payment failure, unhandled exception |
| `ERROR` | A known API failure that you consider important. Manually added by the developer based on how critical the API is | Third-party API call failed, order creation failed, validation failed unexpectedly |
| `SECURITY` | Suspected attack, abuse or unauthorized access | Repeated Invalid OTP from the same user or IP, invalid or tampered token, access denied on a protected resource |
| `HTTP_FILTER_ERROR` | Failures raised in the request filter or middleware layer, before the request reaches business logic | Auth filter rejection, malformed request, rate limit hit, bad headers |
| `WARNING` | Something is off but the request still worked or the user can recover | Occasional Invalid OTP, non-user-friendly error message shown to users, deprecated API used, slow response |
| `SUCCESS` | A successful operation worth tracking | Payment completed, user registered, critical API call succeeded |
| `INFO` | Normal informational logs | Request received, user logged in, scheduled job started |
| `DEBUG` | Fine-grained diagnostic events used during deep debugging or troubleshooting specific endpoints | Detailed payload inspection, step-by-step state trace, temporary diagnostic endpoint |
| `DEFAULT` | Automatic severity calculation based on HTTP status code and request layer (default on `@LogDispatch`) | Standard controllers/endpoints where automatic `SUCCESS` / `WARNING` / `CRITICAL` / `SECURITY` / `HTTP_FILTER_ERROR` resolution is desired |

---

## Automatic Severity Resolution (`LogSeverity.DEFAULT`)

When you do not specify a custom severity on `@LogDispatch`, LogDispatch assigns severity automatically:

| Condition | Resolved Severity |
| :--- | :--- |
| Non-error response (`statusCode < 400`) | `SUCCESS` |
| HTTP `401` (Unauthorized) or `403` (Forbidden) | `SECURITY` |
| Error occurred in a Servlet filter / pre-controller layer | `HTTP_FILTER_ERROR` |
| Unhandled controller exception or `5xx` status | `CRITICAL` |
| Controller `4xx` status (excluding `401`/`403`) | `WARNING` |

---

## Overriding Severity with `@LogDispatch`

Use `@LogDispatch(severity = ...)` on a controller class or method when business impact differs from the HTTP status code default:

```java
import in.maheshlangote.logdispatch.annotation.LogDispatch;
import in.maheshlangote.logdispatch.annotation.LogSeverity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderController {

    // Escalate a known business-critical failure (even on 4xx) to ERROR
    @PostMapping("/api/orders")
    @LogDispatch(
        feature = "OrderManagement",
        severity = LogSeverity.ERROR,
        tags = {"CHECKOUT", "REVENUE_IMPACT"}
    )
    public void createOrder() {
        // ...
    }

    // Escalate payment gateway failures to CRITICAL for immediate action
    @PostMapping("/api/payments/charge")
    @LogDispatch(
        feature = "PaymentGateway",
        severity = LogSeverity.CRITICAL,
        tags = {"PAYMENT", "P0"}
    )
    public void chargeCustomer() {
        // ...
    }
}
```

---

## Best Practices

1. **Reserve `CRITICAL` and `FATAL` for real outages or data/money loss** so on-call alerts stay trustworthy.
2. **Use `ERROR` deliberately on important flows** (e.g., checkout, order creation, third-party integrations) where a known failure still needs priority investigation.
3. **Avoid marking routine client input errors as `CRITICAL`** — let `4xx` validation errors resolve to `WARNING` unless the endpoint is business-critical.
4. **Use `SECURITY` for abuse patterns** (repeated invalid OTPs, tampered JWTs, brute-force attempts) in addition to automatic `401`/`403` classification.
5. **Pair `SUCCESS` with `dispatch-mode: all` or explicit tags** when auditing high-value successful operations like user registration or completed payments.
