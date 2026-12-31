
package com.vcube.securedigitalvault.vault.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.json.JsonMapper;

import com.vcube.securedigitalvault.user.dto.UserRegistrationRequest;
import com.vcube.securedigitalvault.user.dto.UserResponse;
import com.vcube.securedigitalvault.user.repository.UserRepository;
import com.vcube.securedigitalvault.vault.dto.DocumentResponse;
import com.vcube.securedigitalvault.vault.entity.Document;
import com.vcube.securedigitalvault.vault.repository.DocumentRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DocumentRepository documentRepository;

    /*
     * A separate temporary storage directory for this test class.
     * It is different from both development storage and the shared
     * test-profile storage directory.
     */
    private static final Path TEST_STORAGE_ROOT =
            createTemporaryStorageDirectory();

    /*
     * Valid PDF signature: the first eight bytes are "%PDF-1.7".
     * FileValidationService checks the actual file signature,
     * not just the filename or the supplied Content-Type.
     */
    private static final byte[] PDF_CONTENT =
            ("%PDF-1.7\n"
            + "Secure Digital Vault integration test document\n"
            + "%%EOF\n").getBytes(StandardCharsets.US_ASCII);

    private static final String BASIC_AUTH_HEADER =
            "Basic " + Base64.getEncoder().encodeToString(
                    "vaultdev:VaultDev@123".getBytes(StandardCharsets.UTF_8));

    private final List<Long> createdOwnerIds = new ArrayList<>();

    private static Path createTemporaryStorageDirectory() {

        try {
            return Files.createTempDirectory(
                    "secure-digital-vault-document-it-");
        } catch (IOException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    @DynamicPropertySource
    static void registerStorageProperties(DynamicPropertyRegistry registry) {

        registry.add(
                "app.file-storage.location",
                () -> TEST_STORAGE_ROOT.toString());
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 12);
    }

    /*
     * Register a real user through the actual UserController.
     * DocumentService requires the owner to exist before upload.
     */
    private UserResponse registerOwner() throws Exception {

        String suffix = uniqueSuffix();

        UserRegistrationRequest request =
                new UserRegistrationRequest();

        request.setUsername("owner_" + suffix);
        request.setEmail("owner_" + suffix + "@example.com");
        request.setPassword("StrongPass@123");

        MvcResult result = mockMvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        UserResponse response = jsonMapper.readValue(
                result.getResponse().getContentAsString(),
                UserResponse.class);

        createdOwnerIds.add(response.getId());

        return response;
    }

    private MockMultipartFile createPdfFile() {

        return new MockMultipartFile(
                "file",
                "passport.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                PDF_CONTENT);
    }

    /*
     * Upload using the real HTTP endpoint, real services,
     * real database and real filesystem.
     */
    private DocumentResponse uploadDocument(
            Long ownerId, MockMultipartFile file) throws Exception {

        MvcResult result = mockMvc.perform(
                multipart("/api/documents")
                        .file(file)
                        .param("ownerId", ownerId.toString())
                        .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn();

        return jsonMapper.readValue(
                result.getResponse().getContentAsString(),
                DocumentResponse.class);
    }

    private DocumentResponse uploadPdf(Long ownerId) throws Exception {
        return uploadDocument(ownerId, createPdfFile());
    }

    @Test
    @DisplayName("Should upload a document and persist its metadata and physical file")
    void shouldUploadAndPersistDocument() throws Exception {

        UserResponse owner = registerOwner();

        DocumentResponse response =
                uploadPdf(owner.getId());

        assertThat(response.getId()).isNotNull();
        assertThat(response.getOriginalName()).isEqualTo("passport.pdf");
        assertThat(response.getContentType()).isEqualTo("application/pdf");
        assertThat(response.getFileSize()).isEqualTo(PDF_CONTENT.length);
        assertThat(response.getCreatedAt()).isNotNull();

        // Verify metadata was persisted in MySQL
        Document savedDocument = documentRepository.findById(response.getId())
                .orElseThrow();

        assertThat(savedDocument.getOwnerId()).isEqualTo(owner.getId());
        assertThat(savedDocument.getOriginalName()).isEqualTo("passport.pdf");
        assertThat(savedDocument.getContentType()).isEqualTo("application/pdf");
        assertThat(savedDocument.getFileSize()).isEqualTo(PDF_CONTENT.length);
        assertThat(savedDocument.getCreatedAt()).isNotNull();

        // Verify that the actual file exists in test storage
        Path physicalFile = TEST_STORAGE_ROOT
                .resolve(savedDocument.getStoragePath())
                .normalize();

        assertThat(physicalFile.startsWith(TEST_STORAGE_ROOT)).isTrue();
        assertThat(Files.isRegularFile(physicalFile)).isTrue();

        assertThat(Files.readAllBytes(physicalFile))
                .containsExactly(PDF_CONTENT);
    }

    @Test
    @DisplayName("Should list an owner's documents and retrieve document metadata")
    void shouldListAndRetrieveDocuments() throws Exception {

        UserResponse owner = registerOwner();

        DocumentResponse uploadedDocument =
                uploadPdf(owner.getId());

        // Retrieve the owner's document collection
        mockMvc.perform(get("/api/documents")
                .param("ownerId", owner.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(uploadedDocument.getId()))
                .andExpect(jsonPath("$[0].originalName").value("passport.pdf"))
                .andExpect(jsonPath("$[0].createdAt").exists());

        // Retrieve an individual document's metadata
        mockMvc.perform(get("/api/documents/{id}", uploadedDocument.getId())
                .param("ownerId", owner.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uploadedDocument.getId()))
                .andExpect(jsonPath("$.originalName").value("passport.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.fileSize").value(PDF_CONTENT.length))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    @DisplayName("Should download the stored document with its original content and headers")
    void shouldDownloadDocument() throws Exception {

        UserResponse owner = registerOwner();

        DocumentResponse uploadedDocument =
                uploadPdf(owner.getId());

        MvcResult result = mockMvc.perform(
                get("/api/documents/{id}/download", uploadedDocument.getId())
                        .param("ownerId", owner.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CONTENT_TYPE,
                        MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_LENGTH,
                        String.valueOf(PDF_CONTENT.length)))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        containsString("passport.pdf")))
                .andExpect(header().string(
                        "X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        containsString("no-store")))
                .andReturn();

        // Verify that downloaded bytes are identical to uploaded bytes
        assertThat(result.getResponse().getContentAsByteArray())
                .containsExactly(PDF_CONTENT);
    }

    @Test
    @DisplayName("Should delete document metadata and its physical file")
    void shouldDeleteDocument() throws Exception {

        UserResponse owner = registerOwner();

        DocumentResponse uploadedDocument =
                uploadPdf(owner.getId());

        Document savedDocument = documentRepository
                .findById(uploadedDocument.getId())
                .orElseThrow();

        Path physicalFile = TEST_STORAGE_ROOT
                .resolve(savedDocument.getStoragePath())
                .normalize();

        assertThat(Files.exists(physicalFile)).isTrue();

        mockMvc.perform(delete("/api/documents/{id}", uploadedDocument.getId())
                .param("ownerId", owner.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isNoContent());

        // Verify database metadata was deleted
        assertThat(documentRepository.findById(uploadedDocument.getId()))
                .isEmpty();

        // Verify the physical file was deleted
        assertThat(Files.exists(physicalFile)).isFalse();
    }

    @Test
    @DisplayName("Should prevent another owner from accessing or deleting a document")
    void shouldEnforceDocumentOwnership() throws Exception {

        UserResponse firstOwner = registerOwner();
        UserResponse secondOwner = registerOwner();

        DocumentResponse uploadedDocument =
                uploadPdf(firstOwner.getId());

        // Another owner must not retrieve the metadata
        mockMvc.perform(get("/api/documents/{id}", uploadedDocument.getId())
                .param("ownerId", secondOwner.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isNotFound());

        // Another owner must not download the file
        mockMvc.perform(get("/api/documents/{id}/download", uploadedDocument.getId())
                .param("ownerId", secondOwner.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isNotFound());

        // Another owner must not delete the file
        mockMvc.perform(delete("/api/documents/{id}", uploadedDocument.getId())
                .param("ownerId", secondOwner.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isNotFound());

        // The original owner's document must remain untouched
        assertThat(documentRepository.findById(uploadedDocument.getId()))
                .isPresent();

        Document originalDocument = documentRepository
                .findById(uploadedDocument.getId())
                .orElseThrow();

        Path physicalFile = TEST_STORAGE_ROOT
                .resolve(originalDocument.getStoragePath())
                .normalize();

        assertThat(Files.isRegularFile(physicalFile)).isTrue();
    }

    @Test
    @DisplayName("Should reject unsupported file types without storing a file")
    void shouldRejectUnsupportedFileType() throws Exception {

        UserResponse owner = registerOwner();

        MockMultipartFile unsupportedFile = new MockMultipartFile(
                "file",
                "notes.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "This file type is not supported".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/documents")
                .file(unsupportedFile)
                .param("ownerId", owner.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().is(415))
                .andExpect(jsonPath("$.status").value(415));

        // Validation should stop the upload before metadata persistence
        assertThat(documentRepository
                .findAllByOwnerIdOrderByCreatedAtDesc(owner.getId()))
                .isEmpty();

        // FileStorageService.store() should never have been reached
        Path ownerDirectory = TEST_STORAGE_ROOT.resolve("user-" + owner.getId());

        assertThat(Files.exists(ownerDirectory)).isFalse();
    }

    @Test
    @DisplayName("Should reject document upload when the owner does not exist")
    void shouldRejectUploadForNonExistingOwner() throws Exception {

        Long nonExistingOwnerId = Long.MAX_VALUE;

        mockMvc.perform(multipart("/api/documents")
                .file(createPdfFile())
                .param("ownerId", nonExistingOwnerId.toString())
                .header(HttpHeaders.AUTHORIZATION, BASIC_AUTH_HEADER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // The upload must not create any physical storage directory
        Path ownerDirectory = TEST_STORAGE_ROOT
                .resolve("user-" + nonExistingOwnerId);

        assertThat(Files.exists(ownerDirectory)).isFalse();

        assertThat(documentRepository
                .findAllByOwnerIdOrderByCreatedAtDesc(nonExistingOwnerId))
                .isEmpty();
    }

    @AfterEach
    void cleanUpAfterTest() throws IOException {

        try {
            // Remove metadata belonging to users created in this test
            for (Long ownerId : createdOwnerIds) {

                List<Document> documents =
                        documentRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId);

                documentRepository.deleteAll(documents);
            }

            // Remove test users
            if (!createdOwnerIds.isEmpty()) {
                userRepository.deleteAllById(createdOwnerIds);
                createdOwnerIds.clear();
            }

        } finally {
            // Remove all physical files and directories created by this test
            deleteRecursively(TEST_STORAGE_ROOT);
        }
    }

    @AfterAll
    static void cleanUpTestStorageDirectory() throws IOException {
        deleteRecursively(TEST_STORAGE_ROOT);
    }

    private static void deleteRecursively(Path directory) throws IOException {

        if (!Files.exists(directory)) {
            return;
        }

        try (Stream<Path> paths = Files.walk(directory)) {

            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
