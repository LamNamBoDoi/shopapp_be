package com.example.shopapp.controller;

import com.example.shopapp.dtos.ChangePasswordDTO;
import com.example.shopapp.services.security.E2EEKeyService;
import com.example.shopapp.services.User.IUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("${api.prefix}/password")
@RequiredArgsConstructor
@Slf4j
public class PasswordController {

    private final IUserService userService;
    private final E2EEKeyService e2eeKeyService;

    @PostMapping("/prepare-change")
    public ResponseEntity<?> preparePasswordChange(@RequestBody ChangePasswordDTO dto) {
        try {
            Long userId = getCurrentUserId();

            // Verify old password
            boolean isValid = userService.verifyPassword(userId, dto.getOldPassword());
            if (!isValid) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Old password is incorrect"));
            }

            Map<String, String> encryptedBackups = e2eeKeyService.getAllKeyBackups(userId);

            log.info("✅ Prepared password change for user: {}, {} backups found",
                    userId, encryptedBackups.size());

            return ResponseEntity.ok(Map.of(
                    "backups", encryptedBackups,
                    "count", encryptedBackups.size(),
                    "message", "Re-encrypt these keys with new password on client"));

        } catch (Exception e) {
            log.error("❌ Failed to prepare password change", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/complete-change")
    public ResponseEntity<?> completePasswordChange(
            @RequestBody Map<String, Object> request) {
        try {
            Long userId = getCurrentUserId();

            String newPassword = (String) request.get("newPassword");
            @SuppressWarnings("unchecked")
            Map<String, String> reEncryptedBackups = (Map<String, String>) request.get("reEncryptedBackups");

            if (newPassword == null || newPassword.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "New password is required"));
            }

            if (reEncryptedBackups == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Re-encrypted backups are required"));
            }

            // Update password
            userService.updatePassword(userId, newPassword);

            // Save re-encrypted key backups
            for (Map.Entry<String, String> entry : reEncryptedBackups.entrySet()) {
                e2eeKeyService.backupConversationKey(
                        userId,
                        entry.getKey(),
                        entry.getValue());
            }

            log.info("✅ Password changed and {} keys re-encrypted for user: {}",
                    reEncryptedBackups.size(), userId);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Password changed successfully",
                    "keysUpdated", reEncryptedBackups.size()));

        } catch (Exception e) {
            log.error("❌ Failed to complete password change", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new RuntimeException("User not authenticated");
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof com.example.shopapp.models.User) {
            return ((com.example.shopapp.models.User) principal).getId();
        }

        throw new RuntimeException("Unable to get user ID");
    }
}
