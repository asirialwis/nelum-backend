package lk.nelum.banking.platform.web;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/** Logs every call this service makes to another one, and passes the correlation id along. */
class OutgoingCallLog implements ClientHttpRequestInterceptor {

    private static final Logger log = LoggerFactory.getLogger("api.out");

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (CorrelationIdFilter.current() != null) {
            request.getHeaders().set(CorrelationIdFilter.HEADER, CorrelationIdFilter.current());
        }
        String target = request.getURI().getAuthority();
        String api = request.getMethod() + " " + LogText.path(request.getURI().getPath());
        long started = System.nanoTime();
        try {
            ClientHttpResponse response = execution.execute(request, body);
            int status = response.getStatusCode().value();
            long millis = (System.nanoTime() - started) / 1_000_000;
            log.atLevel(RequestLogFilter.levelFor(status))
                    .addKeyValue("target", target).addKeyValue("api", api)
                    .addKeyValue("status", status).addKeyValue("durationMs", millis)
                    .log("calling {} {} -> {} in {} ms", target, api, status, millis);
            return response;
        } catch (IOException e) {
            long millis = (System.nanoTime() - started) / 1_000_000;
            log.atError().addKeyValue("target", target).addKeyValue("api", api).addKeyValue("durationMs", millis)
                    .addKeyValue("errorCode", "NO_ANSWER")
                    .log("calling {} {} -> no answer after {} ms: {}", target, api, millis, e.toString());
            throw e;
        }
    }
}
