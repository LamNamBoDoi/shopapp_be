package com.example.shopapp.response;

import com.example.shopapp.models.ChatMessage;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.time.LocalDateTime;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageResponse {
    private Long id;

    @JsonProperty("chat_room_id")
    private Long chatRoomId;

    @JsonProperty("sender_id")
    private Long senderId;

    @JsonProperty("receiver_id")
    private Long receiverId;

    @JsonProperty("sender_type")
    private String senderType;

    @JsonProperty("message")
    private String message;

    @JsonProperty("message_type")
    private String messageType;

    @JsonProperty("is_read")
    private boolean read;

    @JsonProperty("created_at")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonProperty("file_url")
    private String fileUrl;

    @JsonProperty("video_thumbnail")
    private String videoThumbnail;

    @JsonProperty("is_e2ee")
    private Boolean isE2ee;

    @JsonProperty("encrypted_message")
    private String encryptedMessage;

    @JsonProperty("encrypted_preview")
    private String encryptedPreview;

    public static ChatMessageResponse fromChatMessage(ChatMessage chatMessage) {
        ChatMessageResponse response = ChatMessageResponse.builder()
                .id(chatMessage.getId())
                .chatRoomId(chatMessage.getChatRoom().getId())
                .senderId(chatMessage.getSenderId())
                .receiverId(chatMessage.getReceiverId())
                .senderType(chatMessage.getSenderType().name())
                .message(chatMessage.getMessage())
                .videoThumbnail(chatMessage.getVideoThumbnail())
                .messageType(chatMessage.getMessageType().name())
                .read(chatMessage.getRead())
                .createdAt(chatMessage.getCreatedAt())
                .isE2ee(chatMessage.isE2ee())
                .encryptedMessage(chatMessage.getEncryptedMessage())
                .encryptedPreview(chatMessage.getEncryptedPreview())
                .build();

        if (chatMessage.getMessageType() == ChatMessage.MessageType.IMAGE ||
                chatMessage.getMessageType() == ChatMessage.MessageType.VIDEO) {
            response.setFileUrl(chatMessage.getMessage());
        }

        if (chatMessage.getMessageType() == ChatMessage.MessageType.VIDEO) {
            response.setVideoThumbnail(chatMessage.getVideoThumbnail());
        }

        return response;
    }
}