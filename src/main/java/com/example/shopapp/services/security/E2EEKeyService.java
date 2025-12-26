package com.example.shopapp.services.security;

import com.example.shopapp.models.User;
import com.example.shopapp.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class E2EEKeyService {

    private final UserRepository userRepository;

    /**
     * Lưu public key của user
     * Private key KHÔNG BAO GIỜ gửi lên server
     */
    @Transactional
    public void registerPublicKey(Long userId, String publicKeyBase64) {
        try {
            // Validate public key format
            validatePublicKey(publicKeyBase64);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // Lưu public key vào user profile
            user.setE2eePublicKey(publicKeyBase64);
            user.setE2eeEnabled(true);
            userRepository.save(user);

            log.info("✅ Registered E2EE public key for user: {}", userId);
        } catch (Exception e) {
            log.error("❌ Failed to register public key for user: {}", userId, e);
            throw new RuntimeException("Failed to register public key", e);
        }
    }

    /**
     * Lấy public key của user khác để mã hóa tin nhắn
     */
    public Optional<String> getPublicKey(Long userId) {
        try {
            return userRepository.findById(userId)
                    .map(User::getE2eePublicKey)
                    .filter(key -> key != null && !key.isEmpty());
        } catch (Exception e) {
            log.error("❌ Failed to get public key for user: {}", userId, e);
            return Optional.empty();
        }
    }

    /**
     * Lấy public keys của nhiều users (cho group chat)
     */
    public Map<Long, String> getPublicKeys(Iterable<Long> userIds) {
        Map<Long, String> publicKeys = new HashMap<>();

        for (Long userId : userIds) {
            getPublicKey(userId).ifPresent(key -> publicKeys.put(userId, key));
        }

        return publicKeys;
    }

    /**
     * Backup encrypted conversation key
     * Key được mã hóa bằng password của user
     */
    @Transactional
    public void backupConversationKey(
            Long userId,
            String conversationId,
            String encryptedKey // Đã được encrypt bằng user password ở client
    ) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // Lưu encrypted key backup
            // Note: Key đã được encrypt ở client, server chỉ lưu trữ
            Map<String, String> keyBackups = user.getE2eeKeyBackups();
            if (keyBackups == null) {
                keyBackups = new HashMap<>();
            }
            keyBackups.put(conversationId, encryptedKey);
            user.setE2eeKeyBackups(keyBackups);

            userRepository.save(user);

            log.info("✅ Backed up conversation key for user: {}, conversation: {}",
                    userId, conversationId);
        } catch (Exception e) {
            log.error("❌ Failed to backup conversation key", e);
            throw new RuntimeException("Failed to backup conversation key", e);
        }
    }

    /**
     * Lấy encrypted conversation key backup
     * Client sẽ decrypt bằng password
     */
    public Optional<String> getConversationKeyBackup(Long userId, String conversationId) {
        try {
            return userRepository.findById(userId)
                    .map(User::getE2eeKeyBackups)
                    .map(backups -> backups.get(conversationId));
        } catch (Exception e) {
            log.error("❌ Failed to get conversation key backup", e);
            return Optional.empty();
        }
    }

    /**
     * Lấy tất cả key backups của user (cho recovery)
     */
    public Map<String, String> getAllKeyBackups(Long userId) {
        return userRepository.findById(userId)
                .map(User::getE2eeKeyBackups)
                .orElse(new HashMap<>());
    }

    /**
     * Xóa public key (khi user disable E2EE)
     */
    @Transactional
    public void removePublicKey(Long userId) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            user.setE2eePublicKey(null);
            user.setE2eeEnabled(false);
            userRepository.save(user);

            log.info("✅ Removed E2EE public key for user: {}", userId);
        } catch (Exception e) {
            log.error("❌ Failed to remove public key", e);
            throw new RuntimeException("Failed to remove public key", e);
        }
    }

    /**
     * Rotate public key (security best practice)
     */
    @Transactional
    public void rotatePublicKey(Long userId, String newPublicKeyBase64) {
        try {
            validatePublicKey(newPublicKeyBase64);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            String oldKey = user.getE2eePublicKey();
            user.setE2eePublicKey(newPublicKeyBase64);
            user.setE2eePreviousPublicKey(oldKey); // Keep old key for transition
            user.setE2eeKeyRotatedAt(System.currentTimeMillis());

            userRepository.save(user);

            log.info("✅ Rotated E2EE public key for user: {}", userId);
        } catch (Exception e) {
            log.error("❌ Failed to rotate public key", e);
            throw new RuntimeException("Failed to rotate public key", e);
        }
    }

    /**
     * Validate public key format
     * Accepts Curve25519/X25519 keys (32 bytes) used by Flutter and Web Admin
     */
    private void validatePublicKey(String publicKeyBase64) {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(publicKeyBase64);

            // Both Flutter (X25519) and Web Admin (TweetNaCl) use Curve25519 keys = 32
            // bytes
            if (keyBytes.length == 32) {
                log.info("✅ Curve25519/X25519 public key validated (32 bytes)");
                return;
            }

            // Fallback: Try EC X.509 format (for backwards compatibility)
            if (keyBytes.length >= 64 && keyBytes.length <= 100) {
                try {
                    KeyFactory keyFactory = KeyFactory.getInstance("EC");
                    X509EncodedKeySpec keySpec = new X509EncodedKeySpec(keyBytes);
                    keyFactory.generatePublic(keySpec);
                    log.info("✅ EC X.509 public key validated ({} bytes)", keyBytes.length);
                    return;
                } catch (Exception ignored) {
                    // Not EC X.509, continue to error
                }
            }

            throw new IllegalArgumentException(
                    String.format("Invalid key length: %d bytes (expected 32 for Curve25519 or 64-100 for EC X.509)",
                            keyBytes.length));
        } catch (IllegalArgumentException e) {
            log.error("❌ Invalid public key: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("❌ Failed to validate public key", e);
            throw new IllegalArgumentException("Invalid public key format", e);
        }
    }

    /**
     * Check if user has E2EE enabled
     */
    public boolean isE2EEEnabled(Long userId) {
        return userRepository.findById(userId)
                .map(User::isE2eeEnabled)
                .orElse(false);
    }

    /**
     * Get E2EE status for multiple users
     */
    public Map<Long, Boolean> getE2EEStatus(Iterable<Long> userIds) {
        Map<Long, Boolean> statusMap = new HashMap<>();

        for (Long userId : userIds) {
            statusMap.put(userId, isE2EEEnabled(userId));
        }

        return statusMap;
    }

    /**
     * Generate safety number for key verification
     * Users can compare this out-of-band (phone call, in person)
     */
    public String generateSafetyNumber(Long userId1, Long userId2) {
        try {
            String key1 = getPublicKey(userId1).orElseThrow();
            String key2 = getPublicKey(userId2).orElseThrow();

            // Combine and hash keys to create safety number
            String combined = userId1 < userId2
                    ? key1 + key2
                    : key2 + key1;

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(combined.getBytes());

            // Convert to readable format (12 groups of 5 digits)
            StringBuilder safetyNumber = new StringBuilder();
            for (int i = 0; i < 12; i++) {
                int offset = i * 5;
                if (offset < hash.length - 4) {
                    long value = ((hash[offset] & 0xFF) << 24) |
                            ((hash[offset + 1] & 0xFF) << 16) |
                            ((hash[offset + 2] & 0xFF) << 8) |
                            (hash[offset + 3] & 0xFF);
                    safetyNumber.append(String.format("%05d ", Math.abs(value % 100000)));
                }
            }

            return safetyNumber.toString().trim();
        } catch (Exception e) {
            log.error("❌ Failed to generate safety number", e);
            throw new RuntimeException("Failed to generate safety number", e);
        }
    }
}
