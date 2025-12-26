package com.example.shopapp.dtos;

import com.example.shopapp.models.ChatMessage;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChatMessageDTO {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("chat_room_id")
    private Long chatRoomId;

    @JsonProperty("sender_id")
    private Long senderId;

    @JsonProperty("receiver_id")
    private Long receiverId;

    @JsonProperty("sender_type")
    @NotNull(message = "Sender type is required")
    private ChatMessage.SenderType senderType;

    @JsonProperty("message")
    private String message;

    @JsonProperty("message_type")
    @NotNull(message = "Message type is required")
    private ChatMessage.MessageType messageType;

    @JsonProperty("is_read")
    private boolean read;

    // 🔐 E2EE Fields
    @JsonProperty("encrypted_message")
    private String encryptedMessage; // E2EE encrypted content

    @JsonProperty("search_tokens")
    private java.util.Set<String> searchTokens; // For searchable encryption

    @JsonProperty("encrypted_preview")
    private String encryptedPreview; // For notifications

    @JsonProperty("is_e2ee")
    private Boolean isE2ee = false; // Flag to indicate E2EE message

    @JsonProperty("timestamp")
    private LocalDateTime timestamp; // Message timestamp
}
