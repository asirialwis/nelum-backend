package lk.nelum.banking.platform.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Notes who called and which method answers, for {@link RequestLogFilter}, which runs outside Spring and cannot
 * see either. In development the method is also sent back as a header, so a developer can go from a page to
 * the code behind it.
 */
class RequestDetailsInterceptor implements HandlerInterceptor {

    static final String HEADER = "X-Handled-By";

    private final String service;
    private final boolean sendHeader;

    RequestDetailsInterceptor(String service, boolean sendHeader) {
        this.service = service;
        this.sendHeader = sendHeader;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            String kind = token.getToken().hasClaim("cid") ? "user " : "service ";
            request.setAttribute(RequestLogFilter.CALLER, kind + token.getName());
        }
        if (handler instanceof HandlerMethod method) {
            String name = method.getBeanType().getSimpleName() + "." + method.getMethod().getName();
            request.setAttribute(RequestLogFilter.HANDLER, name);
            if (sendHeader) {
                response.setHeader(HEADER, service + " " + name);
            }
        }
        return true;
    }
}
