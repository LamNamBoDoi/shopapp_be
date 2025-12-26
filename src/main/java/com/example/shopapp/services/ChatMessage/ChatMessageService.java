package com.example.shopapp.services.ChatMessage;

import com.example.shopapp.dtos.ChatMessageDTO;
import com.example.shopapp.models.ChatMessage;
import com.example.shopapp.models.ChatRoom;
import com.example.shopapp.repositories.ChatMessageRepository;
import com.example.shopapp.repositories.ChatRoomRepository;
import com.example.shopapp.response.ChatMessageResponse;
import com.example.shopapp.services.VideoThumbnail.VideoThumbnailService;
import com.example.shopapp.services.security.MessageSanitizationService;
import com.example.shopapp.services.security.MessageEncryptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatMessageService implements IChatMessageService {
    private final ChatMessageRepository messageRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final VideoThumbnailService videoThumbnailService;
    private final MessageSanitizationService sanitizationService;
    private final MessageEncryptionService encryptionService;

    @Value("${app.chat.encryption.enabled:true}")
    private boolean encryptionEnabled;

    @Override
    public ChatMessageResponse saveMessage(ChatMessageDTO chatMessageDTO) {
        ChatRoom chatRoom = chatRoomRepository.findById(chatMessageDTO.getChatRoomId())
                .orElseThrow(() -> new DataAccessException("Chat room not found") {
                });

        String rawContent = chatMessageDTO.getMessage();
        String processedMessage = rawContent;

        // 1. Sanitize text for TEXT messages
        if (chatMessageDTO.getMessageType() == ChatMessage.MessageType.TEXT) {
            processedMessage = sanitizationService.sanitize(rawContent);
        }

        // 2. Handle Video Thumbnail before encryption (using raw URL)
        String videoThumbnail = null;
        if (chatMessageDTO.getMessageType() == ChatMessage.MessageType.VIDEO && rawContent != null) {
            try {
                String filename = rawContent.substring(rawContent.lastIndexOf('/') + 1);
                String videoPath = "uploads/chat/videos/" + filename;
                videoThumbnail = videoThumbnailService.generateThumbnail(videoPath);
            } catch (Exception e) {
                System.err.println("Failed to generate thumbnail: " + e.getMessage());
            }
        }

        // 3. Encrypt Everything (Text, Image URL, Video URL)
        if (encryptionEnabled && processedMessage != null) {
            processedMessage = encryptionService.encrypt(processedMessage);
        }

        ChatMessage message = ChatMessage.builder()
                .chatRoom(chatRoom)
                .senderId(chatMessageDTO.getSenderId())
                .receiverId(chatMessageDTO.getReceiverId())
                .senderType(chatMessageDTO.getSenderType())
                .message(processedMessage)
                .messageType(chatMessageDTO.getMessageType())
                .videoThumbnail(videoThumbnail)
                .read(false)
                .build();

        ChatMessage saved = messageRepository.save(message);
        return convertToResponse(saved);
    }

    private ChatMessageResponse convertToResponse(ChatMessage message) {
        ChatMessageResponse response = ChatMessageResponse.fromChatMessage(message);

        // 🔓 Decrypt for all types before returning to user
        if (encryptionEnabled && message.getMessage() != null) {
            try {
                String decrypted = encryptionService.decrypt(message.getMessage());
                response.setMessage(decrypted);

                // For media, sync decrypted URL to fileUrl
                if (message.getMessageType() == ChatMessage.MessageType.IMAGE ||
                        message.getMessageType() == ChatMessage.MessageType.VIDEO) {
                    response.setFileUrl(decrypted);
                }
            } catch (Exception e) {
                // If decryption fails (e.g. key mismatch for old data), keep original
                System.err.println("Decryption failed for message " + message.getId() + ": " + e.getMessage());
            }
        }
        return response;
    }

    @Override
    public List<ChatMessageResponse> getMessagesByRoom(Long chatRoomId) {
        List<ChatMessage> messages = messageRepository.findByChatRoom_IdOrderByCreatedAtAsc(chatRoomId);
        return messages.stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    public Page<ChatMessageResponse> getMessagesByRoomPaginated(Long chatRoomId, Pageable pageable) {
        Page<ChatMessage> page = messageRepository.findByChatRoom_IdOrderByCreatedAtDesc(chatRoomId, pageable);
        return page.map(this::convertToResponse);
    }

    @Override
    public void markAsRead(Long messageId) {
        messageRepository.findById(messageId).ifPresent(message -> {
            message.setRead(true);
            messageRepository.save(message);
        });
    }

    @Override
    public Long getUnreadCount(Long userId) {
        return messageRepository.countByReceiverIdAndReadFalse(userId);
    }

    @Override
    public int markAllAsRead(Long roomId, Long userId) {
        List<ChatMessage> unreadMessages = messageRepository.findByChatRoom_IdAndReceiverIdAndReadFalse(roomId, userId);
        unreadMessages.forEach(message -> message.setRead(true));
        messageRepository.saveAll(unreadMessages);
        return unreadMessages.size();
    }
}
