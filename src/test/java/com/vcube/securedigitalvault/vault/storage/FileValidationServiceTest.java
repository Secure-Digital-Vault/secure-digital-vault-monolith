package com.vcube.securedigitalvault.vault.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

public class FileValidationServiceTest {

    private FileValidationService validationService;

    @BeforeEach
    void setUp() {
        validationService = new FileValidationService(10 * 1024 * 1024);
    }

    @Test
    @DisplayName("Should accept a valid PDF")
    void shouldAcceptValidPdf() {

        byte[] pdfContent =
                "%PDF-1.7\nTest PDF content".getBytes(StandardCharsets.US_ASCII);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                pdfContent
        );

        ValidatedFile result = validationService.validate(file);

        assertThat(result.originalName()).isEqualTo("passport.pdf");
        assertThat(result.extension()).isEqualTo(".pdf");
        assertThat(result.contentType()).isEqualTo("application/pdf");
    }

    @Test
    @DisplayName("Should reject an unsupported file extension")
    void shouldRejectUnsupportedExtension() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "Some text".getBytes(StandardCharsets.UTF_8)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> validationService.validate(file)
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    @DisplayName("Should reject a text file renamed to PDF")
    void shouldRejectIncorrectPdfSignature() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "fake.pdf",
                "application/pdf",
                "This is plain text".getBytes(StandardCharsets.UTF_8)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> validationService.validate(file)
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Should reject empty files")
    void shouldRejectEmptyFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.pdf",
                "application/pdf",
                new byte[0]
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> validationService.validate(file)
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Should reject files exceeding configured size")
    void shouldRejectOversizedFile() {

        FileValidationService smallLimitValidator =
                new FileValidationService(5);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.pdf",
                "application/pdf",
                new byte[6]
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> smallLimitValidator.validate(file)
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
    }
}