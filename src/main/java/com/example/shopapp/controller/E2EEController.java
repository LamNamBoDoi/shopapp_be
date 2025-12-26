package com.example.shopapp.controller;

import com.example.shopapp.services.security.E2EEKeyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("${api.prefix}/e2ee")
@RequiredArgsConstructor
@Slf4j
public class E2EEController {

    private final E2EEKeyService keyService;

    /**
     * Register public key cho user
     */
    @PostMapping("/register-key")
    public ResponseEntity<?> registerPublicKey(@RequestBody Map<String, String> request) {
        try {
            Long userId = getCurrentUserId();
            String publicKey = request.get("publicKey");

            if (publicKey == null || publicKey.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Public key is required"));
            }

            keyService.registerPublicKey(userId, publicKey);

            log.info("✅ Registered E2EE public key for user: {}", userId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Public key registered successfully"));
        } catch (Exception e) {
            log.error("❌ Failed to register public key", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Get public key của user khác
     */
    @GetMapping("/public-key/{userId}")
    public ResponseEntity<?> getPublicKey(@PathVariable Long userId) {
        try {
            return keyService.getPublicKey(userId)
                    .map(publicKey -> ResponseEntity.ok(Map.of(
                            "userId", userId,
                            "publicKey", publicKey,
                            "e2eeEnabled", true)))
                    .orElse(ResponseEntity.ok(Map.of(
                            "userId", userId,
                            "e2eeEnabled", false,
                            "message", "User has not enabled E2EE")));
        } catch (Exception e) {
            log.error("❌ Failed to get public key", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Get public keys của nhiều users (cho group chat)
     */
    @PostMapping("/public-keys")
    public ResponseEntity<?> getPublicKeys(@RequestBody Map<String, Object> request) {
        try {
            @SuppressWarnings("unchecked")
            Iterable<Long> userIds = (Iterable<Long>) request.get("userIds");

            Map<Long, String> publicKeys = keyService.getPublicKeys(userIds);

            return ResponseEntity.ok(Map.of(
                    "publicKeys", publicKeys));
        } catch (Exception e) {
            log.error("❌ Failed to get public keys", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Backup conversation key (encrypted với user password)
     */
    @PostMapping("/backup-key")
    public ResponseEntity<?> backupConversationKey(@RequestBody Map<String, String> request) {
        try {
            Long userId = getCurrentUserId();
            String conversationId = request.get("conversationId");
            String encryptedKey = request.get("encryptedKey");

            if (conversationId == null || encryptedKey == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "conversationId and encryptedKey are required"));
            }

            keyService.backupConversationKey(userId, conversationId, encryptedKey);

            log.info("✅ Backed up conversation key for user: {}", userId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Conversation key backed up successfully"));
        } catch (Exception e) {
            log.error("❌ Failed to backup conversation key", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Get conversation key backup
     */
    @GetMapping("/backup-key/{conversationId}")
    public ResponseEntity<?> getConversationKeyBackup(@PathVariable String conversationId) {
        try {
            Long userId = getCurrentUserId();

            return keyService.getConversationKeyBackup(userId, conversationId)
                    .map(encryptedKey -> ResponseEntity.ok(Map.of(
                            "conversationId", conversationId,
                            "encryptedKey", encryptedKey)))
                    .orElse(ResponseEntity.ok(Map.of(
                            "conversationId", conversationId,
                            "message", "No backup found")));
        } catch (Exception e) {
            log.error("❌ Failed to get conversation key backup", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Get all key backups (cho recovery)
     */
    @GetMapping("/backups")
    public ResponseEntity<?> getAllKeyBackups() {
        try {
            Long userId = getCurrentUserId();
            Map<String, String> backups = keyService.getAllKeyBackups(userId);

            return ResponseEntity.ok(Map.of(
                    "backups", backups,
                    "count", backups.size()));
        } catch (Exception e) {
            log.error("❌ Failed to get key backups", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Remove public key (disable E2EE)
     */
    @DeleteMapping("/public-key")
    public ResponseEntity<?> removePublicKey() {
        try {
            Long userId = getCurrentUserId();
            keyService.removePublicKey(userId);

            log.info("✅ Removed E2EE public key for user: {}", userId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "E2EE disabled successfully"));
        } catch (Exception e) {
            log.error("❌ Failed to remove public key", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Rotate public key (security best practice)
     */
    @PostMapping("/rotate-key")
    public ResponseEntity<?> rotatePublicKey(@RequestBody Map<String, String> request) {
        try {
            Long userId = getCurrentUserId();
            String newPublicKey = request.get("newPublicKey");

            if (newPublicKey == null || newPublicKey.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "New public key is required"));
            }

            keyService.rotatePublicKey(userId, newPublicKey);

            log.info("✅ Rotated E2EE public key for user: {}", userId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Public key rotated successfully"));
        } catch (Exception e) {
            log.error("❌ Failed to rotate public key", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Check E2EE status
     */
    @GetMapping("/status")
    public ResponseEntity<?> getE2EEStatus() {
        try {
            Long userId = getCurrentUserId();
            boolean enabled = keyService.isE2EEEnabled(userId);

            Map<String, Object> response = new HashMap<>();
            response.put("userId", userId);
            response.put("e2eeEnabled", enabled);

            if (enabled) {
                keyService.getPublicKey(userId).ifPresent(
                        key -> response.put("publicKeyPreview", key.substring(0, Math.min(20, key.length())) + "..."));
            }

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("❌ Failed to get E2EE status", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Generate safety number cho key verification
     */
    @GetMapping("/safety-number/{otherUserId}")
    public ResponseEntity<?> generateSafetyNumber(@PathVariable Long otherUserId) {
        try {
            Long userId = getCurrentUserId();
            String safetyNumber = keyService.generateSafetyNumber(userId, otherUserId);

            return ResponseEntity.ok(Map.of(
                    "userId", userId,
                    "otherUserId", otherUserId,
                    "safetyNumber", safetyNumber));
        } catch (Exception e) {
            log.error("❌ Failed to generate safety number", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Helper: Get current user ID from authentication
     */
    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new RuntimeException("User not authenticated");
        }

        // Assuming User object is in principal
        Object principal = authentication.getPrincipal();
        if (principal instanceof com.example.shopapp.models.User) {
            return ((com.example.shopapp.models.User) principal).getId();
        }

        throw new RuntimeException("Unable to get user ID");
    }
}
