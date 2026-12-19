package com.vcube.securedigitalvault.vault.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FileValidationService {

    private final long maxFileSizeBytes;
    
    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of(".pdf", ".png", ".jpg", ".jpeg");

    public FileValidationService(
            @Value("${app.file-storage.max-file-size-bytes:10485760}")
            long maxFileSizeBytes) {
    	
    		if (maxFileSizeBytes <= 0) {
            throw new IllegalArgumentException(
                    "Maximum file size must be greater than zero"
            );
        }

        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    public ValidatedFile validate(MultipartFile file) {

        // Check whether a file was supplied
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select a file to upload");
        }

        // Check file size
        if (file.getSize() > maxFileSizeBytes) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "File exceeds the allowed size");
        }

        // Obtain and sanitize the original filename
        String originalName = getSafeOriginalName(file.getOriginalFilename());

        // Extract extension
        int dotIndex = originalName.lastIndexOf('.');

        if (dotIndex <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File extension is missing");
        }

        String extension = originalName.substring(dotIndex).toLowerCase(java.util.Locale.ROOT);
        
     // Check whether the extension is supported
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Unsupported file type. Allowed types: PDF, PNG and JPEG"
            );
        }

        try (InputStream inputStream = file.getInputStream()) {

            // Read the first 8 bytes for signature validation
//        		magic bytes verification - Prevents attackers from uploading .exe renamed as .pdf
            byte[] header = inputStream.readNBytes(8);

            String contentType = detectContentType(header, extension);

         // Extension is supported, but actual content is invalid
            if (contentType == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "File content does not match its extension or is corrupted"
                );
            }

            return new ValidatedFile(
                    originalName,
                    extension,
                    contentType
            );

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read uploaded file",
                    ex
            );
        }
    }

//    helper method
    private String getSafeOriginalName(String originalFilename) {

        if (originalFilename == null || originalFilename.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Original filename is missing");
        }

        // Treat both Unix and Windows separators as path separators
        String normalized = originalFilename.replace('\\', '/');

        // Keep only the filename, not any supplied directory path
        String filename = normalized.substring(
                normalized.lastIndexOf('/') + 1
        );

        // Replace control characters
        filename = filename.replaceAll("[\\p{Cntrl}]", "_");

        if (filename.isBlank() || filename.length() > 180) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid filename");
        }

        return filename;
    }

//    helper method
    private String detectContentType(byte[] header, String extension) {

        // PDF signature: %PDF-
        byte[] pdfSignature = "%PDF-".getBytes(StandardCharsets.US_ASCII);

        if (extension.equals(".pdf") && startsWith(header, pdfSignature)) {
            return "application/pdf";
        }

        // PNG signature
        byte[] pngSignature = {
                (byte) 0x89, 0x50, 0x4E, 0x47,
                0x0D, 0x0A, 0x1A, 0x0A
        };

        if (extension.equals(".png") && startsWith(header, pngSignature)) {
            return "image/png";
        }

        // JPEG signature
        boolean isJpeg = header.length >= 3
                && header[0] == (byte) 0xFF
                && header[1] == (byte) 0xD8
                && header[2] == (byte) 0xFF;

        if ((extension.equals(".jpg") || extension.equals(".jpeg")) && isJpeg) {
            return "image/jpeg";
        }

        return null;
    }

    private boolean startsWith(byte[] actual, byte[] expected) {

        if (actual.length < expected.length) {
            return false;
        }

        for (int i = 0; i < expected.length; i++) {
            if (actual[i] != expected[i]) {
                return false;
            }
        }

        return true;
    }
}