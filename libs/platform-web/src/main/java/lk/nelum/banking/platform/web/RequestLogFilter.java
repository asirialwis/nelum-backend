package lk.nelum.banking.platform.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

/**
 * One line per API call: who called what, the result, how long it took and, on failure, where it came from.
 *
 * <p>Never logs bodies, query strings, tokens or account numbers. Keep it that way: logs are copied to more
 * places and read by more people than the database.
 */
public class RequestLogFilter extends OncePerRequestFilter {

    static final String CALLER = RequestLogFilter.class.getName() + ".caller";
    static final String HANDLER = RequestLogFilter.class.getName() + ".handler";
    static final String ERROR_CODE = RequestLogFilter.class.getName() + ".errorCode";
    static final String ERROR_AT = RequestLogFilter.class.getName() + ".errorAt";

    private static final Logger log = LoggerFactory.getLogger("api.in");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator"); // health checks run every few seconds
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long started = System.nanoTime();
        boolean finished = false;
        try {
            chain.doFilter(request, response);
            finished = true;
        } finally {
            write(request, finished ? response.getStatus() : 500, (System.nanoTime() - started) / 1_000_000);
        }
    }

    private static void write(HttpServletRequest request, int status, long millis) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String api = request.getMethod() + " "
                + (pattern == null ? LogText.path(request.getRequestURI()) : pattern.toString());
        Object caller = request.getAttribute(CALLER);
        Object handler = request.getAttribute(HANDLER); // absent when security refused the call
        Object code = request.getAttribute(ERROR_CODE);
        Object at = request.getAttribute(ERROR_AT);

        StringBuilder text = new StringBuilder(api).append(" -> ").append(status)
                .append(" in ").append(millis).append(" ms, called by ").append(caller == null ? "anonymous" : caller);
        var event = log.atLevel(levelFor(status))
                .addKeyValue("api", api)
                .addKeyValue("status", status)
                .addKeyValue("durationMs", millis)
                .addKeyValue("caller", caller == null ? "anonymous" : caller);
        if (handler != null) {
            text.append(", handled by ").append(handler);
            event = event.addKeyValue("handler", handler);
        }
        if (code != null) {
            text.append(", ").append(code).append(" at ").append(at);
            event = event.addKeyValue("errorCode", code).addKeyValue("errorAt", at);
        }
        event.log(text.toString());
    }

    static Level levelFor(int status) {
        return status >= 500 ? Level.ERROR : status >= 400 ? Level.WARN : Level.INFO;
    }
}
