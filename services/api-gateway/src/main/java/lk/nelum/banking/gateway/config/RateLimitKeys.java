package lk.nelum.banking.gateway.config;

import java.security.Principal;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

@Configuration(proxyBeanMethods = false)
class RateLimitKeys {

    /**
     * Sign-in is limited per client address. The web tier calls the gateway, so the client is the last
     * X-Forwarded-For entry. This is only trustworthy while nothing but the web tier can reach the gateway.
     */
    @Bean
    KeyResolver clientIpKey() {
        var resolver = XForwardedRemoteAddressResolver.maxTrustedIndex(1);
        return exchange -> Mono.just("ip:" + resolver.resolve(exchange).getAddress().getHostAddress());
    }

    @Bean
    @Primary
    KeyResolver userKey() {
        return exchange -> exchange.getPrincipal().map(Principal::getName).map(name -> "user:" + name);
    }
}
