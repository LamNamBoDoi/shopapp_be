-- Add video_thumbnail column to chat_messages table
-- Run this SQL script in your MySQL database

ALTER TABLE chat_messages 
ADD COLUMN video_thumbnail VARCHAR(300) NULL 
COMMENT 'Thumbnail path for video messages';

-- Verify the column was added
DESCRIBE chat_messages;
