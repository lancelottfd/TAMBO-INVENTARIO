package pe.tambo.inventario.monitoring;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Agrega requestId y usuario al MDC para que cada línea de log sea
 * rastreable, y registra las peticiones lentas (WARN) o con error 5xx (ERROR).
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
public class MdcFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(MdcFilter.class);
    private static final long UMBRAL_LENTO_MS = 1000;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/css/") || uri.startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long inicio = System.currentTimeMillis();
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        MDC.put("requestId", requestId);
        response.setHeader("X-Request-Id", requestId);
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            MDC.put("user", auth != null && auth.isAuthenticated() ? auth.getName() : "anon");
            chain.doFilter(request, response);
        } finally {
            long ms = System.currentTimeMillis() - inicio;
            int status = response.getStatus();
            if (status >= 500) {
                log.error("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), status, ms);
            } else if (ms > UMBRAL_LENTO_MS) {
                log.warn("Petición lenta: {} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), status, ms);
            } else {
                log.debug("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), status, ms);
            }
            MDC.clear();
        }
    }
}
