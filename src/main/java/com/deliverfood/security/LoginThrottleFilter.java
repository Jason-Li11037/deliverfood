package com.deliverfood.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// Runs before the login filter. It answers 429 without looking at the password, and without checking
// whether the account exists, so a blocked unknown email looks the same as a blocked real one.
// Not a Spring bean on purpose: a bean would also be registered as a servlet filter and run twice.
public class LoginThrottleFilter extends OncePerRequestFilter {

    private final LoginAttemptService loginAttempts;

    public LoginThrottleFilter(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !(HttpMethod.POST.matches(request.getMethod()) && "/login".equals(request.getServletPath()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (loginAttempts.isBlocked(request.getParameter("username"))) {
            response.setStatus(429);
            return;
        }
        chain.doFilter(request, response);
    }
}
