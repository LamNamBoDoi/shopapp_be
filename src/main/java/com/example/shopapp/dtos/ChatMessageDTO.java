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

    @JsonProperty("timestamp")
    private LocalDateTime timestamp; // Message timestamp
}
