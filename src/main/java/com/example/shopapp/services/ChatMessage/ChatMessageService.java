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

        // 🔒 E2EE or regular encryption
        String processedMessage = chatMessageDTO.getMessage();
        boolean isE2ee = chatMessageDTO.getIsE2ee() != null && chatMessageDTO.getIsE2ee();

        if (!isE2ee && chatMessageDTO.getMessageType() == ChatMessage.MessageType.TEXT) {
            // Regular message: Sanitize + Encrypt
            processedMessage = sanitizationService.sanitize(chatMessageDTO.getMessage());
            if (encryptionEnabled) {
                processedMessage = encryptionService.encrypt(processedMessage);
            }
        }

        ChatMessage message = ChatMessage.builder()
                .chatRoom(chatRoom)
                .senderId(chatMessageDTO.getSenderId())
                .receiverId(chatMessageDTO.getReceiverId())
                .senderType(chatMessageDTO.getSenderType())
                .message(processedMessage) // Null if E2EE
                .messageType(chatMessageDTO.getMessageType())
                .read(false)
                .isE2ee(isE2ee)
                .encryptedMessage(chatMessageDTO.getEncryptedMessage())
                .encryptedPreview(chatMessageDTO.getEncryptedPreview())
                .build();

        if (chatMessageDTO.getMessageType() == ChatMessage.MessageType.VIDEO) {
            String fileUrl = chatMessageDTO.getMessage();
            String filename = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
            String videoPath = "uploads/chat/videos/" + filename;

            String thumbnail = videoThumbnailService.generateThumbnail(videoPath);
            message.setVideoThumbnail(thumbnail);
        }

        ChatMessage saved = messageRepository.save(message);

        // 🔓 Decrypt before returning (Only for non-E2EE messages)
        ChatMessageResponse response = ChatMessageResponse.fromChatMessage(saved);
        if (!saved.isE2ee() && saved.getMessageType() == ChatMessage.MessageType.TEXT && encryptionEnabled) {
            try {
                response.setMessage(encryptionService.decrypt(saved.getMessage()));
            } catch (Exception e) {
                System.err.println("Decrypt failed: " + e.getMessage());
            }
        }

        return response;
    }

    @Override
    public List<ChatMessageResponse> getMessagesByRoom(Long chatRoomId) {
        List<ChatMessage> messages = messageRepository.findByChatRoom_IdOrderByCreatedAtAsc(chatRoomId);
        return messages.stream()
                .map(ChatMessageResponse::fromChatMessage)
                .toList();
    }

    @Override
    public Page<ChatMessageResponse> getMessagesByRoomPaginated(Long chatRoomId, Pageable pageable) {
        Page<ChatMessage> page = messageRepository.findByChatRoom_IdOrderByCreatedAtDesc(chatRoomId, pageable);
        return page.map(ChatMessageResponse::fromChatMessage);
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
