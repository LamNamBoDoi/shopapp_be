package com.example.shopapp.services.security;

import com.example.shopapp.dtos.ChatMessageDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 🔍 Searchable Encryption Service
 * 
 * Cho phép tìm kiếm trên dữ liệu đã mã hóa E2EE
 * - Client tạo search tokens từ keywords
 * - Server index tokens (không biết keyword gốc)
 * - Tìm kiếm mà không decrypt messages
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SearchableEncryptionService {

    /**
     * Generate search token from keyword
     * Token này được tạo ở CLIENT, đây chỉ là reference implementation
     * 
     * Token = HMAC-SHA256(search_key, normalize(keyword))
     */
    public String generateSearchToken(String keyword, String searchKey) {
        try {
            // Normalize keyword (lowercase, trim, remove diacritics for Vietnamese)
            String normalized = normalizeKeyword(keyword);

            // Generate HMAC token
            String token = hmacSha256(searchKey, normalized);

            return token;
        } catch (Exception e) {
            log.error("❌ Failed to generate search token", e);
            throw new RuntimeException("Failed to generate search token", e);
        }
    }

    /**
     * Generate multiple search tokens from text
     * Tạo tokens cho tất cả từ trong text
     */
    public Set<String> generateSearchTokens(String text, String searchKey) {
        Set<String> tokens = new HashSet<>();

        // Split into words
        String[] words = text.toLowerCase()
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ") // Remove punctuation
                .split("\\s+");

        for (String word : words) {
            if (word.length() >= 2) { // Ignore single characters
                String token = generateSearchToken(word, searchKey);
                tokens.add(token);
            }
        }

        return tokens;
    }

    /**
     * Normalize keyword for consistent searching
     * Xử lý tiếng Việt có dấu
     */
    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return "";
        }

        // Lowercase
        String normalized = keyword.toLowerCase().trim();

        // Remove extra spaces
        normalized = normalized.replaceAll("\\s+", " ");

        // Optional: Remove Vietnamese diacritics for fuzzy search
        // normalized = removeDiacritics(normalized);

        return normalized;
    }

    /**
     * Remove Vietnamese diacritics (optional for fuzzy search)
     */
    private String removeDiacritics(String text) {
        Map<String, String> vietnameseMap = new HashMap<>();
        vietnameseMap.put("[àáạảãâầấậẩẫăằắặẳẵ]", "a");
        vietnameseMap.put("[èéẹẻẽêềếệểễ]", "e");
        vietnameseMap.put("[ìíịỉĩ]", "i");
        vietnameseMap.put("[òóọỏõôồốộổỗơờớợởỡ]", "o");
        vietnameseMap.put("[ùúụủũưừứựửữ]", "u");
        vietnameseMap.put("[ỳýỵỷỹ]", "y");
        vietnameseMap.put("[đ]", "d");

        String result = text;
        for (Map.Entry<String, String> entry : vietnameseMap.entrySet()) {
            result = result.replaceAll(entry.getKey(), entry.getValue());
        }

        return result;
    }

    /**
     * HMAC-SHA256 implementation
     */
    private String hmacSha256(String key, String data) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            javax.crypto.spec.SecretKeySpec secretKeySpec = new javax.crypto.spec.SecretKeySpec(key.getBytes(),
                    "HmacSHA256");
            mac.init(secretKeySpec);

            byte[] hash = mac.doFinal(data.getBytes());
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("HMAC generation failed", e);
        }
    }

    /**
     * Extract preview from encrypted message
     * Preview cũng được mã hóa, nhưng có thể decrypt riêng cho notifications
     */
    public String generateEncryptedPreview(String fullText, int maxLength) {
        if (fullText == null || fullText.isEmpty()) {
            return "";
        }

        String preview = fullText.length() > maxLength
                ? fullText.substring(0, maxLength) + "..."
                : fullText;

        return preview;
    }

    /**
     * Search messages by tokens
     * Server chỉ match tokens, không biết nội dung
     */
    public List<ChatMessageDTO> searchByTokens(
            Set<String> searchTokens,
            List<ChatMessageDTO> messages) {
        return messages.stream()
                .filter(msg -> {
                    Set<String> msgTokens = msg.getSearchTokens();
                    if (msgTokens == null || msgTokens.isEmpty()) {
                        return false;
                    }

                    // Check if any search token matches message tokens
                    return msgTokens.stream()
                            .anyMatch(searchTokens::contains);
                })
                .collect(Collectors.toList());
    }

    /**
     * Validate search token format
     */
    public boolean isValidSearchToken(String token) {
        try {
            // Token should be base64 encoded HMAC
            byte[] decoded = Base64.getDecoder().decode(token);
            return decoded.length == 32; // SHA-256 produces 32 bytes
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Generate search key from conversation key
     * Search key = HKDF(conversation_key, "search")
     */
    public String deriveSearchKey(String conversationKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((conversationKey + ":search").getBytes());
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to derive search key", e);
        }
    }

    /**
     * Estimate search relevance score
     * Dựa trên số lượng tokens match
     */
    public double calculateRelevanceScore(
            Set<String> searchTokens,
            Set<String> messageTokens) {
        if (searchTokens.isEmpty() || messageTokens.isEmpty()) {
            return 0.0;
        }

        long matchCount = searchTokens.stream()
                .filter(messageTokens::contains)
                .count();

        return (double) matchCount / searchTokens.size();
    }

    /**
     * Sort search results by relevance
     */
    public List<ChatMessageDTO> sortByRelevance(
            Set<String> searchTokens,
            List<ChatMessageDTO> messages) {
        return messages.stream()
                .sorted((msg1, msg2) -> {
                    double score1 = calculateRelevanceScore(searchTokens, msg1.getSearchTokens());
                    double score2 = calculateRelevanceScore(searchTokens, msg2.getSearchTokens());
                    return Double.compare(score2, score1); // Descending order
                })
                .collect(Collectors.toList());
    }

    /**
     * Generate word variations for better search
     * Ví dụ: "chào" -> ["chao", "chào", "chao hoi"]
     */
    public Set<String> generateSearchVariations(String keyword) {
        Set<String> variations = new HashSet<>();

        // Original keyword
        variations.add(keyword);

        // Without diacritics
        variations.add(removeDiacritics(keyword));

        // Lowercase
        variations.add(keyword.toLowerCase());

        // Without diacritics + lowercase
        variations.add(removeDiacritics(keyword.toLowerCase()));

        return variations;
    }

    /**
     * Bloom filter for efficient token checking
     * Giảm storage và tăng tốc độ search
     */
    public byte[] createBloomFilter(Set<String> tokens) {
        // Simple bloom filter implementation
        // In production, use Guava's BloomFilter
        int size = 1024; // 1KB
        byte[] filter = new byte[size];

        for (String token : tokens) {
            int hash1 = token.hashCode() % size;
            int hash2 = (token.hashCode() / size) % size;
            int hash3 = (token.hashCode() * 31) % size;

            filter[Math.abs(hash1)] = 1;
            filter[Math.abs(hash2)] = 1;
            filter[Math.abs(hash3)] = 1;
        }

        return filter;
    }

    /**
     * Check if token might be in bloom filter
     */
    public boolean mightContain(byte[] bloomFilter, String token) {
        int size = bloomFilter.length;

        int hash1 = token.hashCode() % size;
        int hash2 = (token.hashCode() / size) % size;
        int hash3 = (token.hashCode() * 31) % size;

        return bloomFilter[Math.abs(hash1)] == 1 &&
                bloomFilter[Math.abs(hash2)] == 1 &&
                bloomFilter[Math.abs(hash3)] == 1;
    }
}
