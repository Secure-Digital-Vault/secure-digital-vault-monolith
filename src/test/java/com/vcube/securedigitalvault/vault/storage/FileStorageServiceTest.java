
package com.vcube.securedigitalvault.vault.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class FileStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    private FileStorageService fileStorageService;

    private ValidatedFile validatedFile;

    @BeforeEach
    void setUp() {

        fileStorageService =
                new FileStorageService(temporaryDirectory.toString());

        fileStorageService.init();

        validatedFile = new ValidatedFile(
                "passport.pdf",
                ".pdf",
                "application/pdf"
        );
    }

    @Test
    @DisplayName("Should initialize storage directory")
    void shouldInitializeStorageDirectory() {

        assertThat(Files.exists(temporaryDirectory)).isTrue();

        assertThat(Files.isDirectory(temporaryDirectory)).isTrue();
    }

    @Test
    @DisplayName("Should store an uploaded file successfully")
    void shouldStoreFile() throws IOException {

        byte[] content = "%PDF-1.7 Test PDF content".getBytes();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                content
        );

        FileStorageService.StoredFile storedFile =
                fileStorageService.store(1L, file, validatedFile);

        Path storedPath = temporaryDirectory.resolve(
                storedFile.relativePath()
        );

        assertThat(Files.exists(storedPath)).isTrue();

        assertThat(Files.isRegularFile(storedPath)).isTrue();

        assertThat(Files.readAllBytes(storedPath))
                .isEqualTo(content);

        assertThat(storedFile.storedName())
                .endsWith(".pdf");

        assertThat(storedFile.relativePath())
                .startsWith("user-1/");
    }

    @Test
    @DisplayName("Should generate unique filenames for uploaded files")
    void shouldGenerateUniqueFilenames() {

        MockMultipartFile firstFile = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                "First file".getBytes()
        );

        MockMultipartFile secondFile = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                "Second file".getBytes()
        );

        FileStorageService.StoredFile firstStoredFile =
                fileStorageService.store(1L, firstFile, validatedFile);

        FileStorageService.StoredFile secondStoredFile =
                fileStorageService.store(1L, secondFile, validatedFile);

        assertThat(firstStoredFile.storedName())
                .isNotEqualTo(secondStoredFile.storedName());

        assertThat(Files.exists(
                temporaryDirectory.resolve(firstStoredFile.relativePath())
        )).isTrue();

        assertThat(Files.exists(
                temporaryDirectory.resolve(secondStoredFile.relativePath())
        )).isTrue();
    }

    @Test
    @DisplayName("Should create separate directories for different users")
    void shouldCreateSeparateUserDirectories() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                "Test content".getBytes()
        );

        FileStorageService.StoredFile userOneFile =
                fileStorageService.store(1L, file, validatedFile);

        FileStorageService.StoredFile userTwoFile =
                fileStorageService.store(2L, file, validatedFile);

        assertThat(userOneFile.relativePath())
                .startsWith("user-1/");

        assertThat(userTwoFile.relativePath())
                .startsWith("user-2/");

        assertThat(Files.isDirectory(
                temporaryDirectory.resolve("user-1")
        )).isTrue();

        assertThat(Files.isDirectory(
                temporaryDirectory.resolve("user-2")
        )).isTrue();
    }

    @Test
    @DisplayName("Should load an existing file as a Resource")
    void shouldLoadFileAsResource() throws IOException {

        byte[] content = "Test PDF contents".getBytes();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                content
        );

        FileStorageService.StoredFile storedFile =
                fileStorageService.store(1L, file, validatedFile);

        Resource resource =
                fileStorageService.loadAsResource(
                        storedFile.relativePath()
                );

        assertThat(resource.exists()).isTrue();

        assertThat(resource.isReadable()).isTrue();

        assertThat(resource.getContentAsByteArray())
                .isEqualTo(content);
    }

    @Test
    @DisplayName("Should return 404 when loading a missing file")
    void shouldRejectMissingFile() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> fileStorageService.loadAsResource(
                        "user-1/missing.pdf"
                )
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Should delete an existing file")
    void shouldDeleteFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                "Test content".getBytes()
        );

        FileStorageService.StoredFile storedFile =
                fileStorageService.store(1L, file, validatedFile);

        Path storedPath = temporaryDirectory.resolve(
                storedFile.relativePath()
        );

        assertThat(Files.exists(storedPath)).isTrue();

        fileStorageService.delete(storedFile.relativePath());

        assertThat(Files.exists(storedPath)).isFalse();
    }

    @Test
    @DisplayName("Should not fail when deleting a missing file")
    void shouldDeleteMissingFileWithoutError() {

        fileStorageService.delete("user-1/missing.pdf");

        // Files.deleteIfExists() returns false when the file is absent.
        // The service intentionally treats this as a successful operation.
    }

    @Test
    @DisplayName("Should reject path traversal attempts")
    void shouldRejectPathTraversal() {

        assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.loadAsResource(
                        "../outside.txt"
                )
        );
    }

    @Test
    @DisplayName("Should reject blank storage paths")
    void shouldRejectBlankPath() {

        assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.loadAsResource(" ")
        );
    }
}
