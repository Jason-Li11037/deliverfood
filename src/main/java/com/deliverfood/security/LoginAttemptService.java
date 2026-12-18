package com.deliverfood.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;

// Counts failed logins per email, in memory. A blocked email stays blocked until it has gone
// "block-minutes" without a new failed attempt. With several instances each one counts on its own,
// so a shared store such as Redis would be needed to enforce the limit across all of them.
@Component
public class LoginAttemptService {

    private final int maxFailures;
    private final Cache<String, Integer> failures;

    public LoginAttemptService(
            @Value("${app.login.max-failures:5}") int maxFailures,
            @Value("${app.login.block-minutes:15}") long blockMinutes) {
        this.maxFailures = maxFailures;
        // the size limit keeps a flood of made-up emails from filling the memory
        this.failures = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(blockMinutes))
                .maximumSize(10_000)
                .build();
    }

    public boolean isBlocked(String email) {
        Integer count = failures.getIfPresent(key(email));
        return count != null && count >= maxFailures;
    }

    @EventListener
    public void onBadCredentials(AuthenticationFailureBadCredentialsEvent event) {
        failures.asMap().merge(key(event.getAuthentication().getName()), 1, Integer::sum);
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        failures.invalidate(key(event.getAuthentication().getName()));
    }

    private String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
