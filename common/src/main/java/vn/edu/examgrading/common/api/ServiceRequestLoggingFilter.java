package vn.edu.examgrading.common.api;

import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Consistent ingress/egress diagnostics for the servlet-based services. */
@Component
public class ServiceRequestLoggingFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(ServiceRequestLoggingFilter.class);
    private static final String REQUEST_ID = "X-Request-Id";
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String id = request.getHeader(REQUEST_ID);
        try { id = UUID.fromString(id).toString(); } catch (Exception ignored) { id = UUID.randomUUID().toString(); }
        long started = System.nanoTime(); response.setHeader(REQUEST_ID, id); MDC.put(REQUEST_ID, id);
        try {
            log.info("Service request start: method={}, path={}, requestId={}", request.getMethod(), request.getRequestURI(), id);
            chain.doFilter(request, response);
        } catch (Exception ex) {
            log.error("Service request failed: method={}, path={}, requestId={}", request.getMethod(), request.getRequestURI(), id, ex);
            throw ex;
        } finally {
            log.info("Service request completed: method={}, path={}, requestId={}, status={}, durationMs={}", request.getMethod(), request.getRequestURI(), id, response.getStatus(), (System.nanoTime()-started)/1_000_000);
            MDC.remove(REQUEST_ID);
        }
    }
}
