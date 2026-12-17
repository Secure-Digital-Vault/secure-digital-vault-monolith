package com.vcube.securedigitalvault.vault.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import jakarta.annotation.PostConstruct;

@Service
public class FileStorageService {

    private final Path rootLocation;

    public FileStorageService(
            @Value("${app.file-storage.location}") String storageLocation) {

        this.rootLocation = Paths.get(storageLocation)
                .toAbsolutePath()
                .normalize();
    }

    // Create the root storage directory when the application starts
    @PostConstruct
    public void init() {

        try {
            Files.createDirectories(rootLocation);

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Could not initialize file storage directory",
                    ex
            );
        }
    }

    // Store an uploaded file
    public StoredFile store(
            Long ownerId,
            MultipartFile file,
            ValidatedFile validatedFile) {

        // Create a separate directory for each user
        Path userDirectory = rootLocation
                .resolve("user-" + ownerId)
                .normalize();

        if (!userDirectory.startsWith(rootLocation)) {
            throw new IllegalArgumentException("Invalid storage directory");
        }

        // Generate a unique filename
        String storedName = UUID.randomUUID().toString()
                + validatedFile.extension();

        Path targetLocation = userDirectory
                .resolve(storedName)
                .normalize();

        if (!targetLocation.startsWith(userDirectory)) {
            throw new IllegalArgumentException("Invalid file path");
        }

        try {

            // Create the user's directory if it does not exist
            Files.createDirectories(userDirectory);

            // Copy uploaded contents to permanent storage
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetLocation);
            }

            // Store a relative path in the database
            String relativePath = "user-" + ownerId + "/" + storedName;

            return new StoredFile(storedName, relativePath);

        } catch (IOException ex) {

            // Remove any incomplete file created during the failed operation
            try {
                Files.deleteIfExists(targetLocation);
            } catch (IOException cleanupException) {
                ex.addSuppressed(cleanupException);
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not store uploaded file",
                    ex
            );
        }
    }

    // Load a file for downloading
    public Resource loadAsResource(String relativePath) {

        Path fileLocation = resolvePath(relativePath);

        if (!Files.isRegularFile(fileLocation)
                || !Files.isReadable(fileLocation)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Stored file was not found");
        }

        return new FileSystemResource(fileLocation);
    }

    // Delete a stored file
    public void delete(String relativePath) {

        Path fileLocation = resolvePath(relativePath);

        try {
            Files.deleteIfExists(fileLocation);

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not delete stored file",
                    ex
            );
        }
    }

    // Resolve a relative database path safely
//    helper method
    private Path resolvePath(String relativePath) {

        if (relativePath == null || relativePath.isBlank()) {
            throw new IllegalArgumentException("Invalid storage path");
        }

        Path fileLocation = rootLocation
                .resolve(relativePath)
                .normalize();

        // Prevent paths from escaping the storage root
        if (!fileLocation.startsWith(rootLocation)) {
            throw new IllegalArgumentException("Invalid storage path");
        }

        return fileLocation;
    }

    // Information returned after a successful storage operation
    public record StoredFile(
            String storedName,
            String relativePath) {
    }
}