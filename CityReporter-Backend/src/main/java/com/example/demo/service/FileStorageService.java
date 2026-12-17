package com.example.demo.service;

import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.ResourceNotFoundException;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.*;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class FileStorageService {

    private final Path fileStorageLocation;
    private static final List<String> ALLOWED_EXTENSIONS = Arrays.asList(".jpg", ".jpeg", ".png", ".webp");
    private static final List<String> ALLOWED_MIME_TYPES = Arrays.asList("image/jpeg", "image/png", "image/webp");

    public FileStorageService(@Value("${app.upload.dir:./uploads}") String uploadDir) {
        this.fileStorageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(this.fileStorageLocation);
        } catch (Exception ex) {
            throw new RuntimeException("Could not initialize storage directory", ex);
        }
    }

    public StoredFile storeFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BadRequestException("Failed to store empty file");
        }

        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "image.jpg");
        String extension = getFileExtension(originalFilename).toLowerCase();

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Invalid file format. Allowed formats: " + ALLOWED_EXTENSIONS);
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType)) {
            throw new BadRequestException("Invalid file content type: " + contentType);
        }

        String fileKey = UUID.randomUUID().toString() + extension;

        try {
            if (fileKey.contains("..")) {
                throw new BadRequestException("Filename contains invalid path sequence " + fileKey);
            }

            byte[] fileBytes = file.getBytes();
            if (!hasValidImageMagicBytes(fileBytes, extension)) {
                throw new BadRequestException("Uploaded file content does not match allowed image format: " + extension);
            }

            Path targetLocation = this.fileStorageLocation.resolve(fileKey).normalize();
            if (!targetLocation.startsWith(this.fileStorageLocation)) {
                throw new BadRequestException("Resolved upload path escapes storage directory");
            }
            Files.write(targetLocation, fileBytes);

            // Ensure uploaded files are mirrored across both root and backend uploads directories
            try {
                Path altBackend = Paths.get("CityReporter-Backend", "uploads", fileKey).toAbsolutePath().normalize();
                if (Files.exists(altBackend.getParent()) && !altBackend.equals(targetLocation)) {
                    Files.copy(targetLocation, altBackend, StandardCopyOption.REPLACE_EXISTING);
                }
                Path altRoot = Paths.get("uploads", fileKey).toAbsolutePath().normalize();
                if (Files.exists(altRoot.getParent()) && !altRoot.equals(targetLocation)) {
                    Files.copy(targetLocation, altRoot, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception ignored) {}

            String fileUrl = "/api/v1/media/download/" + fileKey;

            return new StoredFile(fileKey, fileUrl, contentType, file.getSize());
        } catch (IOException ex) {
            throw new RuntimeException("Could not store file " + originalFilename + ". Please try again!", ex);
        }
    }

    public Resource loadFileAsResource(String fileKey) {
        String sanitizedKey = sanitizeDownloadKey(fileKey);
        try {
            List<Path> candidateRoots = Arrays.asList(
                    this.fileStorageLocation,
                    Paths.get("CityReporter-Backend", "uploads").toAbsolutePath().normalize(),
                    Paths.get("..", "CityReporter-Backend", "uploads").toAbsolutePath().normalize(),
                    Paths.get("uploads").toAbsolutePath().normalize(),
                    Paths.get("..", "uploads").toAbsolutePath().normalize()
            );

            for (Path root : candidateRoots) {
                Path candidate = root.resolve(sanitizedKey).normalize();
                if (!candidate.startsWith(root)) {
                    throw new BadRequestException("Invalid file path traversal attempt: " + fileKey);
                }
                if (Files.exists(candidate) && Files.isRegularFile(candidate) && Files.isReadable(candidate)) {
                    Resource resource = new UrlResource(candidate.toUri());
                    if (resource.exists() && resource.isReadable()) {
                        return resource;
                    }
                }
            }

            throw new ResourceNotFoundException("File not found: " + sanitizedKey);
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("File not found: " + sanitizedKey);
        }
    }

    public boolean deleteFile(String fileKey) {
        if (fileKey == null || fileKey.isBlank()) {
            return false;
        }
        String sanitizedKey;
        try {
            sanitizedKey = sanitizeDownloadKey(fileKey);
        } catch (BadRequestException ex) {
            return false;
        }

        List<Path> candidateRoots = Arrays.asList(
                this.fileStorageLocation,
                Paths.get("CityReporter-Backend", "uploads").toAbsolutePath().normalize(),
                Paths.get("..", "CityReporter-Backend", "uploads").toAbsolutePath().normalize(),
                Paths.get("uploads").toAbsolutePath().normalize(),
                Paths.get("..", "uploads").toAbsolutePath().normalize()
        );

        boolean deletedAny = false;
        for (Path root : candidateRoots) {
            Path candidate = root.resolve(sanitizedKey).normalize();
            if (!candidate.startsWith(root)) {
                continue;
            }
            try {
                if (Files.deleteIfExists(candidate)) {
                    deletedAny = true;
                }
            } catch (IOException ignored) {
            }
        }
        return deletedAny;
    }

    private String sanitizeDownloadKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new BadRequestException("File key is required");
        }
        String normalized = rawKey.trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.isEmpty()
                || normalized.contains("\0")
                || normalized.contains("..")
                || normalized.contains("\\")
                || normalized.contains(":")) {
            throw new BadRequestException("Invalid or unsafe file key");
        }
        String ext = getFileExtension(normalized).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("Unsupported file type for media download");
        }
        return normalized;
    }

    private boolean hasValidImageMagicBytes(byte[] bytes, String extension) {
        if (bytes == null || bytes.length < 4) {
            return false;
        }
        if (".jpg".equals(extension) || ".jpeg".equals(extension)) {
            return (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
        }
        if (".png".equals(extension)) {
            return bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 0x50
                    && bytes[2] == 0x4E
                    && bytes[3] == 0x47
                    && bytes[4] == 0x0D
                    && bytes[5] == 0x0A
                    && bytes[6] == 0x1A
                    && bytes[7] == 0x0A;
        }
        if (".webp".equals(extension)) {
            return bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        return false;
    }

    private String getFileExtension(String filename) {
        int lastIndex = filename.lastIndexOf('.');
        if (lastIndex == -1) {
            return "";
        }
        return filename.substring(lastIndex);
    }

    public static class StoredFile {
        private final String fileKey;
        private final String fileUrl;
        private final String fileType;
        private final long fileSize;

        public StoredFile(String fileKey, String fileUrl, String fileType, long fileSize) {
            this.fileKey = fileKey;
            this.fileUrl = fileUrl;
            this.fileType = fileType;
            this.fileSize = fileSize;
        }

        public String getFileKey() { return fileKey; }
        public String getFileUrl() { return fileUrl; }
        public String getFileType() { return fileType; }
        public long getFileSize() { return fileSize; }
    }
}
