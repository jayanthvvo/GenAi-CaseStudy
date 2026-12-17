package com.example.demo.controller;

import com.example.demo.dto.response.ApiResponse;
import com.example.demo.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/media")
@Tag(name = "Media & File Storage", description = "Endpoints for uploading complaint photos and downloading resolution proof images")
public class FileUploadController {

    private final FileStorageService fileStorageService;

    public FileUploadController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload an image (JPEG, PNG, WebP) up to 10MB")
    public ResponseEntity<ApiResponse<FileStorageService.StoredFile>> uploadFile(@RequestParam("file") MultipartFile file) {
        FileStorageService.StoredFile storedFile = fileStorageService.storeFile(file);
        return new ResponseEntity<>(ApiResponse.created("File uploaded successfully", storedFile), HttpStatus.CREATED);
    }

    @GetMapping("/download/{*fileKey}")
    @Operation(summary = "Download or stream an uploaded evidence photo")
    public ResponseEntity<Resource> downloadFile(@PathVariable String fileKey, HttpServletRequest request) {
        if (fileKey != null && fileKey.startsWith("/")) {
            fileKey = fileKey.substring(1);
        }
        Resource resource = fileStorageService.loadFileAsResource(fileKey);

        String contentType = null;
        try {
            contentType = request.getServletContext().getMimeType(resource.getFile().getAbsolutePath());
        } catch (IOException ex) {
            // Fallback to default octet stream
        }

        if (contentType == null) {
            contentType = "application/octet-stream";
        }
        boolean safeInlineImage = "image/jpeg".equalsIgnoreCase(contentType)
                || "image/png".equalsIgnoreCase(contentType)
                || "image/webp".equalsIgnoreCase(contentType);
        String dispositionType = safeInlineImage ? "inline" : "attachment";
        String safeFilename = (resource.getFilename() != null ? resource.getFilename() : "evidence")
                .replaceAll("[^a-zA-Z0-9._-]", "_");

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(safeInlineImage ? contentType : "application/octet-stream"))
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, dispositionType + "; filename=\"" + safeFilename + "\"")
                .body(resource);
    }
}
