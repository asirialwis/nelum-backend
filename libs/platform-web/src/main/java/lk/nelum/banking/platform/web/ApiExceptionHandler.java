package lk.nelum.banking.platform.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** One error format for every service: RFC 9457 problem details plus {@code code} and {@code correlationId}. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(ApiException e, HttpServletRequest request) {
        forLog(request, e.code(), e);
        return ResponseEntity.status(e.status()).body(problem(e.status(), e.code(), e.getMessage()));
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(AccessDeniedException e, HttpServletRequest request) {
        forLog(request, "FORBIDDEN", e);
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not allowed to do this"));
    }

    /** Another service did not answer. {@link OutgoingCallLog} has already logged which one. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(ResourceAccessException e, HttpServletRequest request) {
        forLog(request, "SERVICE_UNAVAILABLE", e);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(problem(HttpStatus.SERVICE_UNAVAILABLE,
                "SERVICE_UNAVAILABLE", "This service is not available right now. Try again in a few minutes"));
    }

    /** Details go to the log, never to the client. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(Exception e, HttpServletRequest request) {
        forLog(request, "INTERNAL_ERROR", e);
        log.error("Unhandled exception", e);
        return ResponseEntity.internalServerError()
                .body(problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong on our side"));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        forLog(((ServletWebRequest) request).getRequest(), "VALIDATION_FAILED", e);
        ProblemDetail body = problem(status, "VALIDATION_FAILED", "Some fields are not valid");
        Map<String, String> fields = new TreeMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
        body.setProperty("fields", fields);
        return ResponseEntity.status(status).headers(headers).body(body);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        forLog(((ServletWebRequest) request).getRequest(), e.getClass().getSimpleName(), e);
        ProblemDetail detail = body instanceof ProblemDetail p ? p : ProblemDetail.forStatus(status);
        detail.setProperty("code", status.is5xxServerError() ? "INTERNAL_ERROR" : "BAD_REQUEST");
        detail.setProperty("correlationId", CorrelationIdFilter.current());
        return ResponseEntity.status(status).headers(headers).body(detail);
    }

    private static void forLog(HttpServletRequest request, String code, Exception e) {
        request.setAttribute(RequestLogFilter.ERROR_CODE, code);
        request.setAttribute(RequestLogFilter.ERROR_AT, LogText.location(e));
    }

    private static ProblemDetail problem(HttpStatusCode status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        problem.setProperty("correlationId", CorrelationIdFilter.current());
        return problem;
    }
}
