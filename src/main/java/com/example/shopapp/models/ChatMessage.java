package com.example.shopapp.models;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Setter
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "chat_messages")
public class ChatMessage extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "chat_room_id")
    private ChatRoom chatRoom;

    @Column(name = "sender_id")
    private Long senderId;

    @Column(name = "receiver_id")
    private Long receiverId;

    @Column(name = "message")
    private String message;

    @Column(name = "video_thumbnail", length = 300)
    private String videoThumbnail;

    @Column(name = "is_read")
    private Boolean read;

    @Column(name = "encrypted_message", columnDefinition = "TEXT")
    private String encryptedMessage; // E2EE encrypted content

    @Column(name = "encrypted_preview", columnDefinition = "TEXT")
    private String encryptedPreview; // For notifications (also encrypted)

    @Builder.Default
    @Column(name = "is_e2ee")
    private boolean isE2ee = false; // Flag to indicate E2EE message

    // Helper method
    public Long getChatRoomId() {
        return chatRoom != null ? chatRoom.getId() : null;
    }

    public void setChatRoomId(Long chatRoomId) {
        if (this.chatRoom == null) {
            this.chatRoom = new ChatRoom();
        }
        this.chatRoom.setId(chatRoomId);
    }

    public enum MessageType {
        TEXT, IMAGE, VIDEO
    }

    public enum SenderType {
        CUSTOMER, ADMIN
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false)
    private MessageType messageType;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false)
    private SenderType senderType;
}
