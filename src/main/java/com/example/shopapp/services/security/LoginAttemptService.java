package com.example.shopapp.services.security;

import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brute Force Protection Service
 * Chống dò mật khẩu - lock account sau nhiều lần thử sai
 */
@Service
public class LoginAttemptService {

    private final Map<String, Integer> attemptsCache = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> lockoutCache = new ConcurrentHashMap<>();

    private static final int MAX_ATTEMPTS = 5;
    private static final int LOCKOUT_DURATION_MINUTES = 15;

    public void loginFailed(String identifier) {
        if (identifier == null || identifier.trim().isEmpty())
            return;

        int attempts = attemptsCache.getOrDefault(identifier, 0);
        attempts++;
        attemptsCache.put(identifier, attempts);

        if (attempts >= MAX_ATTEMPTS) {
            lockoutCache.put(identifier, LocalDateTime.now().plusMinutes(LOCKOUT_DURATION_MINUTES));
        }
    }

    public void loginSucceeded(String identifier) {
        if (identifier == null || identifier.trim().isEmpty())
            return;
        attemptsCache.remove(identifier);
        lockoutCache.remove(identifier);
    }

    public boolean isBlocked(String identifier) {
        if (identifier == null || identifier.trim().isEmpty())
            return false;

        LocalDateTime unlockTime = lockoutCache.get(identifier);
        if (unlockTime == null)
            return false;

        if (LocalDateTime.now().isAfter(unlockTime)) {
            lockoutCache.remove(identifier);
            attemptsCache.remove(identifier);
            return false;
        }
        return true;
    }

    public int getRemainingAttempts(String identifier) {
        if (identifier == null || identifier.trim().isEmpty())
            return MAX_ATTEMPTS;
        int attempts = attemptsCache.getOrDefault(identifier, 0);
        return Math.max(0, MAX_ATTEMPTS - attempts);
    }

    public long getLockoutTimeRemaining(String identifier) {
        if (identifier == null || identifier.trim().isEmpty())
            return 0;

        LocalDateTime unlockTime = lockoutCache.get(identifier);
        if (unlockTime == null)
            return 0;

        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(unlockTime))
            return 0;

        return java.time.Duration.between(now, unlockTime).toMinutes();
    }

    public int getFailedAttempts(String identifier) {
        if (identifier == null || identifier.trim().isEmpty())
            return 0;
        return attemptsCache.getOrDefault(identifier, 0);
    }

    public void unlockAccount(String identifier) {
        if (identifier == null || identifier.trim().isEmpty())
            return;
        attemptsCache.remove(identifier);
        lockoutCache.remove(identifier);
    }
}
