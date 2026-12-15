package com.learning.ExpenseTracker.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.ExpenseTracker.dto.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * Limits POST /auth/login and POST /auth/register per client address and answers 429 when exceeded.
 * The client address is the TCP peer unless {@code app.rate-limit.trusted-proxies} is set, in which case
 * only the X-Forwarded-For entry appended by the outermost trusted proxy is used (entries a client can
 * forge itself are ignored).
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/auth/login";
    private static final String REGISTER_PATH = "/auth/register";

    private final boolean enabled;
    private final int trustedProxies;
    private final FixedWindowRateLimiter loginLimiter;
    private final FixedWindowRateLimiter registerLimiter;
    private final ObjectMapper objectMapper;

    public AuthRateLimitFilter(@Value("${app.rate-limit.enabled}") boolean enabled,
                               @Value("${app.rate-limit.login.capacity}") int loginCapacity,
                               @Value("${app.rate-limit.login.window-seconds}") long loginWindowSeconds,
                               @Value("${app.rate-limit.register.capacity}") int registerCapacity,
                               @Value("${app.rate-limit.register.window-seconds}") long registerWindowSeconds,
                               @Value("${app.rate-limit.max-tracked-clients}") int maxTrackedClients,
                               @Value("${app.rate-limit.trusted-proxies}") int trustedProxies,
                               ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.trustedProxies = Math.max(0, trustedProxies);
        this.loginLimiter = new FixedWindowRateLimiter(
                loginCapacity, loginWindowSeconds * 1000, maxTrackedClients, System::currentTimeMillis);
        this.registerLimiter = new FixedWindowRateLimiter(
                registerCapacity, registerWindowSeconds * 1000, maxTrackedClients, System::currentTimeMillis);
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled || !"POST".equals(request.getMethod())) {
            return true;
        }
        String path = path(request);
        return !LOGIN_PATH.equals(path) && !REGISTER_PATH.equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        FixedWindowRateLimiter limiter = LOGIN_PATH.equals(path(request)) ? loginLimiter : registerLimiter;
        long retryAfterSeconds = limiter.tryAcquire(clientAddressFor(request));
        if (retryAfterSeconds == 0) {
            chain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.TOO_MANY_REQUESTS.value(),
                HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                "Too many attempts. Please try again in " + retryAfterSeconds + " seconds."));
    }

    public String clientAddressFor(HttpServletRequest request) {
        if (trustedProxies > 0) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                String[] hops = forwarded.split(",");
                int index = hops.length - trustedProxies;
                if (index >= 0) {
                    String address = hops[index].trim();
                    if (!address.isEmpty()) {
                        return address;
                    }
                }
            }
        }
        return request.getRemoteAddr();
    }

    private static String path(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
