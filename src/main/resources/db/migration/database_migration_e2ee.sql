-- 🔐 E2EE Database Migration
-- Add E2EE support to existing database

-- 1. Add E2EE fields to users table
ALTER TABLE users 
ADD COLUMN IF NOT EXISTS e2ee_public_key TEXT,
ADD COLUMN IF NOT EXISTS e2ee_enabled BOOLEAN DEFAULT FALSE,
ADD COLUMN IF NOT EXISTS e2ee_previous_public_key TEXT,
ADD COLUMN IF NOT EXISTS e2ee_key_rotated_at BIGINT;

-- 2. Create table for encrypted key backups
CREATE TABLE IF NOT EXISTS user_e2ee_key_backups (
    user_id INT NOT NULL,
    conversation_id VARCHAR(255) NOT NULL,
    encrypted_key TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, conversation_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_user_id (user_id),
    INDEX idx_conversation_id (conversation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Add E2EE fields to chat_messages table
ALTER TABLE chat_messages
ADD COLUMN IF NOT EXISTS encrypted_message TEXT,
ADD COLUMN IF NOT EXISTS encrypted_preview TEXT,
ADD COLUMN IF NOT EXISTS is_e2ee BOOLEAN DEFAULT FALSE;

-- 4. Create table for search tokens (searchable encryption)
CREATE TABLE IF NOT EXISTS message_search_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    message_id BIGINT NOT NULL,
    search_token VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (message_id) REFERENCES chat_messages(id) ON DELETE CASCADE,
    INDEX idx_message_id (message_id),
    INDEX idx_search_token (search_token),
    UNIQUE KEY unique_message_token (message_id, search_token)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Create indexes for better performance
CREATE INDEX IF NOT EXISTS idx_chat_messages_e2ee 
ON chat_messages(is_e2ee, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_chat_messages_receiver_e2ee 
ON chat_messages(receiver_id, is_e2ee, is_read);

CREATE INDEX IF NOT EXISTS idx_users_e2ee_enabled 
ON users(e2ee_enabled);

-- 6. Add comments for documentation
ALTER TABLE users 
MODIFY COLUMN e2ee_public_key TEXT COMMENT 'User public key for E2EE (X25519)',
MODIFY COLUMN e2ee_enabled BOOLEAN DEFAULT FALSE COMMENT 'Whether user has E2EE enabled',
MODIFY COLUMN e2ee_previous_public_key TEXT COMMENT 'Previous public key (for key rotation)',
MODIFY COLUMN e2ee_key_rotated_at BIGINT COMMENT 'Timestamp when key was last rotated';

ALTER TABLE chat_messages
MODIFY COLUMN encrypted_message TEXT COMMENT 'E2EE encrypted message content (server cannot decrypt)',
MODIFY COLUMN encrypted_preview TEXT COMMENT 'Encrypted preview for notifications',
MODIFY COLUMN is_e2ee BOOLEAN DEFAULT FALSE COMMENT 'Flag indicating E2EE message';

-- 7. Create view for E2EE statistics (optional)
CREATE OR REPLACE VIEW v_e2ee_stats AS
SELECT 
    COUNT(DISTINCT u.id) as total_e2ee_users,
    COUNT(DISTINCT CASE WHEN cm.is_e2ee = TRUE THEN cm.id END) as total_e2ee_messages,
    COUNT(DISTINCT CASE WHEN cm.is_e2ee = FALSE THEN cm.id END) as total_plain_messages,
    ROUND(COUNT(DISTINCT CASE WHEN cm.is_e2ee = TRUE THEN cm.id END) * 100.0 / 
          NULLIF(COUNT(DISTINCT cm.id), 0), 2) as e2ee_percentage
FROM users u
LEFT JOIN chat_messages cm ON (u.id = cm.sender_id OR u.id = cm.receiver_id)
WHERE u.e2ee_enabled = TRUE;

-- 8. Verify migration
SELECT 
    'users' as table_name,
    COUNT(*) as total_rows,
    SUM(CASE WHEN e2ee_enabled = TRUE THEN 1 ELSE 0 END) as e2ee_enabled_count
FROM users
UNION ALL
SELECT 
    'chat_messages' as table_name,
    COUNT(*) as total_rows,
    SUM(CASE WHEN is_e2ee = TRUE THEN 1 ELSE 0 END) as e2ee_messages_count
FROM chat_messages
UNION ALL
SELECT 
    'user_e2ee_key_backups' as table_name,
    COUNT(*) as total_rows,
    COUNT(DISTINCT user_id) as unique_users
FROM user_e2ee_key_backups
UNION ALL
SELECT 
    'message_search_tokens' as table_name,
    COUNT(*) as total_rows,
    COUNT(DISTINCT message_id) as unique_messages
FROM message_search_tokens;

-- ✅ Migration complete!
-- Run this script in your MySQL database
