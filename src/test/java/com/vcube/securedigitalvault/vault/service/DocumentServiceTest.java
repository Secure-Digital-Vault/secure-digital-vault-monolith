
package com.vcube.securedigitalvault.vault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.vcube.securedigitalvault.user.dto.UserResponse;
import com.vcube.securedigitalvault.user.service.UserService;
import com.vcube.securedigitalvault.vault.dto.DocumentResponse;
import com.vcube.securedigitalvault.vault.entity.Document;
import com.vcube.securedigitalvault.vault.repository.DocumentRepository;
import com.vcube.securedigitalvault.vault.storage.FileStorageService;
import com.vcube.securedigitalvault.vault.storage.FileStorageService.StoredFile;
import com.vcube.securedigitalvault.vault.storage.FileValidationService;
import com.vcube.securedigitalvault.vault.storage.ValidatedFile;

@ExtendWith(MockitoExtension.class)
public class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private FileValidationService fileValidationService;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private UserService userService;

    @InjectMocks
    private DocumentService documentService;

    private MockMultipartFile file;
    private ValidatedFile validatedFile;
    private StoredFile storedFile;

    @BeforeEach
    void setUp() {

        file = new MockMultipartFile(
                "file",
                "passport.pdf",
                "application/pdf",
                "%PDF-1.7 Test PDF".getBytes()
        );

        validatedFile = new ValidatedFile(
                "passport.pdf",
                ".pdf",
                "application/pdf"
        );

        storedFile = new StoredFile(
                "generated-file.pdf",
                "user-1/generated-file.pdf"
        );
    }

    private UserResponse createUserResponse() {

        UserResponse response = new UserResponse();

        response.setId(1L);
        response.setUsername("testuser");
        response.setEmail("test@example.com");

        return response;
    }

    private Document createDocument(Long id) {

        Document document = new Document();

        document.setId(id);
        document.setOwnerId(1L);
        document.setOriginalName("passport.pdf");
        document.setStoredName("generated-file.pdf");
        document.setContentType("application/pdf");
        document.setFileSize(100L);
        document.setStoragePath("user-1/generated-file.pdf");

        return document;
    }

    // --------------------------------------------------
    // UPLOAD TESTS
    // --------------------------------------------------

    @Test
    @DisplayName("Should upload document successfully")
    void shouldUploadDocument() {

        when(userService.getUserById(1L))
                .thenReturn(createUserResponse());

        when(fileValidationService.validate(file))
                .thenReturn(validatedFile);

        when(fileStorageService.store(1L, file, validatedFile))
                .thenReturn(storedFile);

        when(documentRepository.save(any(Document.class)))
                .thenAnswer(invocation -> {

                    Document document = invocation.getArgument(0);

                    document.setId(1L);

                    return document;
                });

        DocumentResponse response =
                documentService.uploadDocument(1L, file);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getOriginalName()).isEqualTo("passport.pdf");
        assertThat(response.getContentType()).isEqualTo("application/pdf");
        assertThat(response.getFileSize()).isEqualTo( file.getSize());

        verify(userService).getUserById(1L);
        verify(fileValidationService).validate(file);
        verify(fileStorageService).store(1L, file, validatedFile);
        verify(documentRepository).save(any(Document.class));

        verify(fileStorageService, never())
                .delete(anyString());
    }

    @Test
    @DisplayName("Should not upload when owner does not exist")
    void shouldRejectUploadForUnknownOwner() {

        when(userService.getUserById(999L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> documentService.uploadDocument(999L, file)
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        verify(fileValidationService, never()).validate(any());
        verify(fileStorageService, never()).store(
                anyLong(), any(), any()
        );
        verify(documentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should delete stored file if metadata saving fails")
    void shouldCleanupFileWhenMetadataSaveFails() {

        when(userService.getUserById(1L))
                .thenReturn(createUserResponse());

        when(fileValidationService.validate(file))
                .thenReturn(validatedFile);

        when(fileStorageService.store(1L, file, validatedFile))
                .thenReturn(storedFile);

        when(documentRepository.save(any(Document.class)))
                .thenThrow(new RuntimeException("Database failure"));

        assertThrows(
                RuntimeException.class,
                () -> documentService.uploadDocument(1L, file)
        );

        verify(fileStorageService).delete(
                "user-1/generated-file.pdf"
        );
    }

    // --------------------------------------------------
    // DOCUMENT LISTING TESTS
    // --------------------------------------------------

    @Test
    @DisplayName("Should list documents belonging to an owner")
    void shouldGetDocumentsByOwner() {

        Document document = createDocument(1L);

        when(userService.getUserById(1L))
                .thenReturn(createUserResponse());

        when(documentRepository.findAllByOwnerIdOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(document));

        List<DocumentResponse> responses =
                documentService.getDocumentsByOwner(1L);

        assertThat(responses).hasSize(1);

        assertThat(responses.get(0).getOriginalName())
                .isEqualTo("passport.pdf");

        verify(documentRepository)
                .findAllByOwnerIdOrderByCreatedAtDesc(1L);
    }

    // --------------------------------------------------
    // DOCUMENT RETRIEVAL TESTS
    // --------------------------------------------------

    @Test
    @DisplayName("Should retrieve document metadata")
    void shouldGetDocumentById() {

        Document document = createDocument(1L);

        when(documentRepository.findByIdAndOwnerId(1L, 1L))
                .thenReturn(Optional.of(document));

        DocumentResponse response =
                documentService.getDocumentById(1L, 1L);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getOriginalName())
                .isEqualTo("passport.pdf");
    }

    @Test
    @DisplayName("Should not retrieve another owner's document")
    void shouldRejectDocumentOfAnotherOwner() {

        when(documentRepository.findByIdAndOwnerId(1L, 2L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> documentService.getDocumentById(1L, 2L)
        );

        assertThat(exception.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --------------------------------------------------
    // DOWNLOAD TESTS
    // --------------------------------------------------

    @Test
    @DisplayName("Should download document successfully")
    void shouldDownloadDocument() {

        Document document = createDocument(1L);

        Resource resource = new ByteArrayResource(
                "Test PDF contents".getBytes()
        );

        when(documentRepository.findByIdAndOwnerId(1L, 1L))
                .thenReturn(Optional.of(document));

        when(fileStorageService.loadAsResource(
                "user-1/generated-file.pdf"
        )).thenReturn(resource);

        DocumentService.DownloadedDocument result =
                documentService.downloadDocument(1L, 1L);

        assertThat(result.resource()).isEqualTo(resource);
        assertThat(result.originalName()).isEqualTo("passport.pdf");
        assertThat(result.contentType()).isEqualTo("application/pdf");

        verify(fileStorageService)
                .loadAsResource("user-1/generated-file.pdf");
    }

    // --------------------------------------------------
    // DELETE TESTS
    // --------------------------------------------------

    @Test
    @DisplayName("Should delete document and physical file")
    void shouldDeleteDocument() {

        Document document = createDocument(1L);

        when(documentRepository.findByIdAndOwnerId(1L, 1L))
                .thenReturn(Optional.of(document));

        documentService.deleteDocument(1L, 1L);

        verify(documentRepository).delete(document);

        verify(fileStorageService).delete(
                "user-1/generated-file.pdf"
        );
    }
}
