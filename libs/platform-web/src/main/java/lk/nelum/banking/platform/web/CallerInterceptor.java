package lk.nelum.banking.platform.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.servlet.HandlerInterceptor;

/** Remembers the caller for {@link RequestLogFilter}, which runs outside Spring Security and cannot see it. */
class CallerInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            String kind = token.getToken().hasClaim("cid") ? "user " : "service ";
            request.setAttribute(RequestLogFilter.CALLER, kind + token.getName());
        }
        return true;
    }
}
