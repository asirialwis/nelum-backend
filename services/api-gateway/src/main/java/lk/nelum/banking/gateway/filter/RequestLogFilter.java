package lk.nelum.banking.gateway.filter;

import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Starts the correlation id and logs each request with the service it was sent to. Runs before security and
 * rate limiting, so requests they refuse are logged too. Ids sent by clients are not trusted.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestLogFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger("api.in");
    private static final String HEADER = "X-Correlation-Id";
    private static final Pattern LONG_NUMBER = Pattern.compile("(?<=/)\\d{6,}(?=/|$)");
    private static final Pattern UNSAFE = Pattern.compile("[^A-Za-z0-9/_.*-]");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (path.startsWith("/actuator")) {
            return chain.filter(exchange);
        }
        String id = UUID.randomUUID().toString();
        long started = System.nanoTime();
        exchange.getResponse().beforeCommit(() -> {
            exchange.getResponse().getHeaders().set(HEADER, id);
            return Mono.empty();
        });
        ServerWebExchange tagged = exchange.mutate().request(r -> r.headers(h -> h.set(HEADER, id))).build();
        return chain.filter(tagged)
                .doOnSuccess(done -> write(tagged, path, id, started, null))
                .doOnError(error -> write(tagged, path, id, started, error));
    }

    private static void write(ServerWebExchange exchange, String path, String id, long started, Throwable error) {
        int status = status(exchange, error);
        long millis = (System.nanoTime() - started) / 1_000_000;
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        String target = route == null ? "nowhere" : route.getUri().getAuthority();
        String api = exchange.getRequest().getMethod() + " " + safe(path);
        Level level = status >= 500 ? Level.ERROR : status >= 400 ? Level.WARN : Level.INFO;
        log.atLevel(level)
                .addKeyValue("correlationId", id).addKeyValue("api", api).addKeyValue("target", target)
                .addKeyValue("status", status).addKeyValue("durationMs", millis)
                .log("{} -> {} in {} ms, sent to {}{} [{}]", api, status, millis, target,
                        error == null ? "" : ", " + error.getClass().getSimpleName(), id);
    }

    /** With an error, the response status is set only after this filter has run. */
    private static int status(ServerWebExchange exchange, Throwable error) {
        if (error instanceof ResponseStatusException e) {
            return e.getStatusCode().value();
        }
        if (error != null) {
            return 500;
        }
        return exchange.getResponse().getStatusCode() == null ? 200 : exchange.getResponse().getStatusCode().value();
    }

    private static String safe(String path) {
        String clean = UNSAFE.matcher(LONG_NUMBER.matcher(path).replaceAll("***")).replaceAll("_");
        return clean.length() > 120 ? clean.substring(0, 120) : clean;
    }
}
