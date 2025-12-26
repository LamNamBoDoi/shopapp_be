package com.example.shopapp.services.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 📊 Security Audit Service
 * Log tất cả security events
 */
@Service
public class SecurityAuditService {

    private static final Logger logger = LoggerFactory.getLogger(SecurityAuditService.class);

    public void logLoginAttempt(String identifier, boolean success, String ipAddress) {
        if (success) {
            logger.info("✅ LOGIN SUCCESS - User: {} - IP: {}", identifier, ipAddress);
        } else {
            logger.warn("❌ LOGIN FAILED - User: {} - IP: {}", identifier, ipAddress);
        }
    }

    public void logAccountLockout(String identifier, int attempts, long lockoutMinutes) {
        logger.warn("🔒 ACCOUNT LOCKED - User: {} - Failed attempts: {} - Lockout: {} minutes",
                identifier, attempts, lockoutMinutes);
    }

    public void logUnauthorizedAccess(String userId, String resource, String action) {
        logger.warn("⚠️ UNAUTHORIZED ACCESS - User: {} - Resource: {} - Action: {}",
                userId, resource, action);
    }

    public void logDataExport(String userId, String dataType, int recordCount) {
        logger.info("📤 DATA EXPORT - User: {} - Type: {} - Records: {}",
                userId, dataType, recordCount);
    }

    public void logPasswordChange(String userId, boolean success) {
        if (success) {
            logger.info("🔑 PASSWORD CHANGED - User: {}", userId);
        } else {
            logger.warn("🔑 PASSWORD CHANGE FAILED - User: {}", userId);
        }
    }

    public void logFileUpload(String userId, String filename, long sizeBytes, String fileType) {
        logger.info("📁 FILE UPLOAD - User: {} - File: {} - Size: {} bytes - Type: {}",
                userId, filename, sizeBytes, fileType);
    }

    public void logFailedFileUpload(String userId, String filename, String reason) {
        logger.warn("📁 FILE UPLOAD FAILED - User: {} - File: {} - Reason: {}",
                userId, filename, reason);
    }

    public void logXssAttempt(String userId, String input) {
        logger.warn("⚠️ XSS ATTEMPT DETECTED - User: {} - Input: {}",
                userId, sanitizeForLog(input));
    }

    public void logTokenGeneration(String userId, String tokenType) {
        logger.info("🎫 TOKEN GENERATED - User: {} - Type: {}", userId, tokenType);
    }

    private String sanitizeForLog(String input) {
        if (input == null)
            return "null";
        if (input.length() > 200) {
            input = input.substring(0, 200) + "...";
        }
        input = input.replaceAll("[\r\n]", " ");
        return input;
    }
}
