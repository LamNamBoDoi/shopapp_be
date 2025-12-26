package com.example.shopapp.services.security;

import org.springframework.stereotype.Service;
import java.util.regex.Pattern;

/**
 * ✅ Input Validation Service
 * Validate tất cả user inputs
 */
@Service
public class InputValidationService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern VIETNAM_PHONE_PATTERN = Pattern.compile(
            "^0\\d{9,10}$");

    public boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty())
            return false;
        if (email.length() > 100)
            return false;
        return EMAIL_PATTERN.matcher(email).matches();
    }

    public boolean isValidPhoneNumber(String phone) {
        if (phone == null || phone.trim().isEmpty())
            return false;
        phone = phone.replaceAll("[\\s()-]", "");
        return VIETNAM_PHONE_PATTERN.matcher(phone).matches();
    }

    public boolean isStrongPassword(String password) {
        if (password == null || password.length() < 8)
            return false;
        boolean hasLetter = password.matches(".*[a-zA-Z].*");
        boolean hasDigit = password.matches(".*\\d.*");
        return hasLetter && hasDigit;
    }

    public String sanitize(String input) {
        if (input == null)
            return null;
        input = input.replaceAll("('|(--)|;|\\*|/\\*|\\*/)", "");
        input = input.replaceAll("(?i)<script.*?>.*?</script.*?>", "");
        input = input.replaceAll("<[^>]*>", "");
        return input.trim();
    }

    public boolean isValidPrice(Double price) {
        if (price == null)
            return false;
        return price >= 0 && price <= 1000000000;
    }
}
