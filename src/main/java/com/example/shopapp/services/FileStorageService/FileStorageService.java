package com.example.shopapp.services.FileStorageService;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class FileStorageService {

    private final Path uploadDir = Paths.get("uploads");
    private final Path chatImageDir = Paths.get("uploads/chat/images");
    private final Path chatVideoDir = Paths.get("uploads/chat/videos");

    private static final long MAX_VIDEO_SIZE = 100 * 1024 * 1024; // 100MB
    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024; // 10MB

    public FileStorageService() throws IOException {
        if (!Files.exists(uploadDir)) {
            Files.createDirectories(uploadDir);
        }
        if (!Files.exists(chatImageDir)) {
            Files.createDirectories(chatImageDir);
        }
        if (!Files.exists(chatVideoDir)) {
            Files.createDirectories(chatVideoDir);
        }
    }

    public String storeFile(MultipartFile file) throws IOException {
        if (!isImageFile(file) || file.getOriginalFilename() == null) {
            throw new IOException("Invalid image format");
        }
        String filename = StringUtils.cleanPath(file.getOriginalFilename());
        String uniqueFilename = UUID.randomUUID().toString() + "_" + filename;
        Path destination = uploadDir.resolve(uniqueFilename);
        Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);
        return uniqueFilename;
    }

    public List<String> storeFiles(List<MultipartFile> files) throws IOException {
        List<String> filenames = new ArrayList<>();
        for (MultipartFile file : files) {
            if (!file.isEmpty()) {
                filenames.add(storeFile(file));
            }
        }
        return filenames;
    }

    public void deleteFile(String filename) throws IOException {
        if (filename == null || filename.isEmpty()) {
            return;
        }

        Path filePath = uploadDir.resolve(filename);
        if (Files.exists(filePath)) {
            Files.delete(filePath);
            System.out.println("Đã xóa file: " + filename);
        } else {
            System.out.println("Không tìm thấy file để xóa: " + filename);
        }
    }

    private boolean isImageFile(MultipartFile file) {
        String contentType = file.getContentType();
        return contentType != null && contentType.startsWith("image/");
    }

    private static final List<String> VIDEO_EXTENSIONS = List.of("mp4", "mov", "avi", "mkv", "webm");

    private boolean isVideoFile(MultipartFile file) {
        // 1. Check MIME type
        String contentType = file.getContentType();
        if (contentType != null && contentType.startsWith("video/")) {
            return true;
        }

        // 2. Fallback: check extension
        String filename = file.getOriginalFilename();
        if (filename == null)
            return false;

        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        return VIDEO_EXTENSIONS.contains(ext);
    }

    public String storeChatImage(MultipartFile file, Long roomId) throws IOException {
        if (!isImageFile(file)) {
            throw new IOException("File is not an image");
        }

        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new IOException("Image size exceeds maximum allowed size of 10MB");
        }

        if (file.getOriginalFilename() == null) {
            throw new IOException("Invalid image file");
        }

        String filename = StringUtils.cleanPath(file.getOriginalFilename());
        String uniqueFilename = UUID.randomUUID().toString() + "_" + filename;

        Path destination = chatImageDir.resolve(uniqueFilename);
        Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);

        return "/images/chat/image/" + uniqueFilename;
    }

    public String storeChatVideo(MultipartFile file, Long roomId) throws IOException {
        if (!isVideoFile(file)) {
            throw new IOException("File is not a video");
        }

        if (file.getSize() > MAX_VIDEO_SIZE) {
            throw new IOException("Video size exceeds maximum allowed size of 100MB");
        }

        if (file.getOriginalFilename() == null) {
            throw new IOException("Invalid video file");
        }

        String filename = StringUtils.cleanPath(file.getOriginalFilename());
        String uniqueFilename = UUID.randomUUID().toString() + "_" + filename;

        Path destination = chatVideoDir.resolve(uniqueFilename);
        Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);

        return "/videos/chat/video/" + uniqueFilename;
    }
}