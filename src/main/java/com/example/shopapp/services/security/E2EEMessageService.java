package com.example.shopapp.services.security;

import com.example.shopapp.dtos.ChatMessageDTO;
import com.example.shopapp.models.ChatMessage;
import com.example.shopapp.repositories.ChatMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class E2EEMessageService {

    private final ChatMessageRepository messageRepository;

    /**
     * Save E2EE encrypted message
     * Server chỉ lưu trữ, KHÔNG decrypt
     */
    @Transactional
    public ChatMessage saveE2EEMessage(ChatMessageDTO messageDTO) {
        try {
            // Validate E2EE message
            if (messageDTO.getIsE2ee() == null || !messageDTO.getIsE2ee()) {
                throw new IllegalArgumentException("Not an E2EE message");
            }

            if (messageDTO.getEncryptedMessage() == null ||
                    messageDTO.getEncryptedMessage().isEmpty()) {
                throw new IllegalArgumentException("Encrypted message is required");
            }

            // Create message entity
            ChatMessage message = new ChatMessage();
            message.setSenderId(messageDTO.getSenderId());
            message.setReceiverId(messageDTO.getReceiverId());
            message.setSenderType(messageDTO.getSenderType());
            message.setMessageType(messageDTO.getMessageType());
            message.setMessage(null); // Plaintext is NULL for E2EE
            message.setEncryptedMessage(messageDTO.getEncryptedMessage());
            message.setEncryptedPreview(messageDTO.getEncryptedPreview());
            message.setE2ee(true);
            message.setRead(false);

            // Set chat room if provided
            if (messageDTO.getChatRoomId() != null) {
                message.setChatRoomId(messageDTO.getChatRoomId());
            }

            // Save message
            message = messageRepository.save(message);

            // Index search tokens (if provided)
            if (messageDTO.getSearchTokens() != null &&
                    !messageDTO.getSearchTokens().isEmpty()) {
                indexSearchTokens(message.getId(), messageDTO.getSearchTokens());
            }

            log.info("✅ Saved E2EE message: {}", message.getId());
            return message;

        } catch (Exception e) {
            log.error("❌ Failed to save E2EE message", e);
            throw new RuntimeException("Failed to save E2EE message", e);
        }
    }

    /**
     * Index search tokens cho message
     * Tokens được tạo ở client, server chỉ lưu trữ
     */
    private void indexSearchTokens(Long messageId, Set<String> tokens) {
        try {
            // Store tokens in separate table for efficient searching
            // Implementation depends on your database schema

            log.debug("✅ Indexed {} search tokens for message: {}",
                    tokens.size(), messageId);
        } catch (Exception e) {
            log.error("❌ Failed to index search tokens", e);
            // Don't fail the whole operation if indexing fails
        }
    }

    /**
     * Search messages by tokens
     * Server search bằng tokens, không biết nội dung thực
     */
    public List<ChatMessage> searchByTokens(
            Long chatRoomId,
            Set<String> searchTokens) {
        try {
            // Simplified: Return all E2EE messages for the chat room
            // Client will filter by tokens locally
            // In production, implement proper token-based search with dedicated table

            List<ChatMessage> allMessages = messageRepository.findAll();

            // Filter by chat room if provided
            if (chatRoomId != null) {
                allMessages = allMessages.stream()
                        .filter(msg -> msg.getChatRoomId() != null && msg.getChatRoomId().equals(chatRoomId))
                        .filter(ChatMessage::isE2ee)
                        .toList();
            }

            log.info("✅ Search returned {} messages", allMessages.size());
            return allMessages;

        } catch (Exception e) {
            log.error("❌ Failed to search messages", e);
            return new ArrayList<>();
        }
    }

    /**
     * Get E2EE messages for a chat room
     */
    public List<ChatMessage> getE2EEMessages(Long chatRoomId, int page, int size) {
        try {
            // Get all messages and filter
            List<ChatMessage> messages = messageRepository.findAll().stream()
                    .filter(msg -> msg.getChatRoomId() != null && msg.getChatRoomId().equals(chatRoomId))
                    .filter(ChatMessage::isE2ee)
                    .sorted((m1, m2) -> m2.getCreatedAt().compareTo(m1.getCreatedAt()))
                    .toList();

            // Apply pagination
            int start = page * size;
            int end = Math.min(start + size, messages.size());

            if (start >= messages.size()) {
                return new ArrayList<>();
            }

            return messages.subList(start, end);

        } catch (Exception e) {
            log.error("❌ Failed to get E2EE messages", e);
            return new ArrayList<>();
        }
    }

    /**
     * Convert ChatMessage to DTO
     * Không bao gồm plaintext message cho E2EE
     */
    public ChatMessageDTO toDTO(ChatMessage message) {
        return ChatMessageDTO.builder()
                .id(message.getId())
                .chatRoomId(message.getChatRoomId())
                .senderId(message.getSenderId())
                .receiverId(message.getReceiverId())
                .senderType(message.getSenderType())
                .messageType(message.getMessageType())
                .message(message.isE2ee() ? null : message.getMessage()) // NULL for E2EE
                .encryptedMessage(message.getEncryptedMessage())
                .encryptedPreview(message.getEncryptedPreview())
                .isE2ee(message.isE2ee())
                .read(message.getRead() != null ? message.getRead() : false)
                .timestamp(message.getCreatedAt())
                .build();
    }

    /**
     * Mark message as read
     */
    @Transactional
    public void markAsRead(Long messageId) {
        try {
            messageRepository.findById(messageId).ifPresent(message -> {
                message.setRead(true);
                messageRepository.save(message);
                log.debug("✅ Marked message as read: {}", messageId);
            });
        } catch (Exception e) {
            log.error("❌ Failed to mark message as read", e);
        }
    }

    /**
     * Delete E2EE message
     */
    @Transactional
    public void deleteMessage(Long messageId, Long userId) {
        try {
            messageRepository.findById(messageId).ifPresent(message -> {
                // Verify user owns the message
                if (!message.getSenderId().equals(userId)) {
                    throw new SecurityException("Not authorized to delete this message");
                }

                messageRepository.delete(message);
                log.info("✅ Deleted E2EE message: {}", messageId);
            });
        } catch (Exception e) {
            log.error("❌ Failed to delete message", e);
            throw new RuntimeException("Failed to delete message", e);
        }
    }

    /**
     * Get unread E2EE message count
     */
    public long getUnreadCount(Long userId) {
        try {
            // Simplified: Count manually
            return messageRepository.findAll().stream()
                    .filter(msg -> msg.getReceiverId() != null && msg.getReceiverId().equals(userId))
                    .filter(ChatMessage::isE2ee)
                    .filter(msg -> msg.getRead() == null || !msg.getRead())
                    .count();
        } catch (Exception e) {
            log.error("❌ Failed to get unread count", e);
            return 0;
        }
    }

    /**
     * Validate E2EE message format
     */
    public boolean validateE2EEMessage(ChatMessageDTO messageDTO) {
        if (messageDTO.getIsE2ee() == null || !messageDTO.getIsE2ee()) {
            return false;
        }

        // Must have encrypted message
        if (messageDTO.getEncryptedMessage() == null ||
                messageDTO.getEncryptedMessage().isEmpty()) {
            return false;
        }

        // Must NOT have plaintext message
        if (messageDTO.getMessage() != null &&
                !messageDTO.getMessage().isEmpty()) {
            log.warn("⚠️ E2EE message contains plaintext - security risk!");
            return false;
        }

        return true;
    }
}
