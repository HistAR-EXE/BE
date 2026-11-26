package com.histar.be.feedback;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Browser shortcuts for the split local Maven + Vite development servers. */
@Component
@Profile("default | local | dev")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LocalWebPreviewFilter extends OncePerRequestFilter {
    private static final Set<String> ROUTES = Set.of("/", "/feedback", "/admin/feedback", "/admin/oc");
    private static final Set<String> LOOPBACK = Set.of("localhost", "127.0.0.1", "::1", "[::1]", "0:0:0:0:0:0:0:1");
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if ("GET".equals(request.getMethod()) && LOOPBACK.contains(request.getServerName())
                && LOOPBACK.contains(request.getRemoteAddr()) && ROUTES.contains(request.getRequestURI())
                && String.valueOf(request.getHeader("Accept")).contains("text/html")) {
            response.sendRedirect("http://localhost:5173" + request.getRequestURI());
            return;
        }
        chain.doFilter(request, response);
    }
}
