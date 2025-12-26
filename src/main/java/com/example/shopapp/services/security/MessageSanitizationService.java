package com.example.shopapp.services.security;

import org.springframework.stereotype.Service;

/**
 * 🔒 XSS Protection Service
 * Sanitize user input để ngăn chặn Cross-Site Scripting attacks
 */
@Service
public class MessageSanitizationService {

    public String sanitize(String message) {
        if (message == null || message.trim().isEmpty()) {
            return "";
        }

        // Remove dangerous HTML tags
        message = message.replaceAll("(?i)<script.*?>.*?</script.*?>", "");
        message = message.replaceAll("(?i)<iframe.*?>.*?</iframe.*?>", "");
        message = message.replaceAll("(?i)<object.*?>.*?</object.*?>", "");
        message = message.replaceAll("(?i)on\\w+\\s*=", ""); // onclick, onerror, etc.
        message = message.replaceAll("(?i)javascript:", "");

        // Escape HTML
        message = message
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#x27;");

        // Limit length
        if (message.length() > 10000) {
            message = message.substring(0, 10000);
        }

        return message.trim();
    }

    public String sanitizeFilename(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            return "unnamed_file";
        }
        filename = filename.replaceAll("[/\\\\]", "");
        filename = filename.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (filename.length() > 255) {
            filename = filename.substring(0, 255);
        }
        return filename;
    }
}
