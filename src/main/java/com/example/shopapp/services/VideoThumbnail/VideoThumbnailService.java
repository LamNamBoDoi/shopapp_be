package com.example.shopapp.services.VideoThumbnail;

import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

@Service
@Slf4j
public class VideoThumbnailService implements IVideoThumbnailService {

    @Override
    public String generateThumbnail(String videoPath) {
        try {
            String thumbnailName = UUID.randomUUID() + "_thumb.jpg";
            String thumbnailPath = "uploads/chat/thumbnails/" + thumbnailName; // Fixed: added /
            new File("uploads/chat/thumbnails").mkdirs();

            // Try to use ffmpeg from PATH first, fallback to full path
            String ffmpegCommand = "ffmpeg";

            // If ffmpeg not in PATH, use full path (change this to your actual path)
            File ffmpegInPath = new File("D:\\ffmpeg\\bin\\ffmpeg.exe");
            if (ffmpegInPath.exists()) {
                ffmpegCommand = ffmpegInPath.getAbsolutePath();
            }

            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegCommand, "-i", videoPath,
                    "-ss", "00:00:01",
                    "-vframes", "1",
                    "-vf", "scale=320:-1",
                    "-y", thumbnailPath);

            Process process = pb.start();
            process.waitFor(5, TimeUnit.SECONDS);

            // Return URL path instead of just filename
            return process.exitValue() == 0 ? "/images/chat/video/thumbnail/" + thumbnailName : null;
        } catch (Exception e) {
            log.error("Thumbnail generation failed", e);
            return null;
        }
    }
}
