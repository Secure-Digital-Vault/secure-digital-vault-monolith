
package com.vcube.securedigitalvault.vault.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import com.vcube.securedigitalvault.vault.entity.Document;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class DocumentRepositoryTest {

    @Autowired
    private DocumentRepository documentRepository;

    // Helper method to create a document
    private Document createDocument(
            Long ownerId,
            String originalName) {

        Document document = new Document();

        document.setOwnerId(ownerId);
        document.setOriginalName(originalName);
        document.setStoredName("stored-" + originalName);
        document.setContentType("application/pdf");
        document.setFileSize(1024L);
        document.setStoragePath(
                "user-" + ownerId + "/stored-" + originalName
        );

        return document;
    }

    // 1. Save a document
    @Test
    @DisplayName("should save a document successfully")
    void shouldSaveDocument() {

        Document document = createDocument(
                1L,
                "passport.pdf"
        );

        Document savedDocument =
                documentRepository.saveAndFlush(document);

        assertThat(savedDocument.getId()).isNotNull();
        assertThat(savedDocument.getOwnerId()).isEqualTo(1L);
        assertThat(savedDocument.getOriginalName())
                .isEqualTo("passport.pdf");
    }

    // 2. Find all documents belonging to an owner
    @Test
    @DisplayName("should find all documents belonging to an owner successfully")
    void shouldFindAllDocumentsByOwnerId() {

        documentRepository.saveAndFlush(
                createDocument(1L, "passport.pdf")
        );

        documentRepository.saveAndFlush(
                createDocument(1L, "degree.pdf")
        );

        documentRepository.saveAndFlush(
                createDocument(2L, "license.pdf")
        );

        List<Document> documents =
                documentRepository
                        .findAllByOwnerIdOrderByCreatedAtDesc(1L);

        assertThat(documents).hasSize(2);

        assertThat(documents)
                .allMatch(document ->
                        document.getOwnerId().equals(1L));
    }

    // 3. Verify descending creation-date ordering
    @Test
    @DisplayName("should return documents in desc createdAt order")
    void shouldReturnDocumentsInDescendingCreatedAtOrder() {

        Document firstDocument =
                documentRepository.saveAndFlush(
                        createDocument(1L, "first.pdf")
                );

        Document secondDocument =
                documentRepository.saveAndFlush(
                        createDocument(1L, "second.pdf")
                );

        Document thirdDocument =
                documentRepository.saveAndFlush(
                        createDocument(1L, "third.pdf")
                );

        // Assign controlled timestamps to test sorting reliably.
        LocalDateTime baseTime = LocalDateTime.of(
                2026, 1, 1, 10, 0
        );

        firstDocument.setCreatedAt(baseTime);
        secondDocument.setCreatedAt(baseTime.plusMinutes(1));
        thirdDocument.setCreatedAt(baseTime.plusMinutes(2));

        documentRepository.saveAllAndFlush(
                List.of(firstDocument, secondDocument, thirdDocument)
        );

        List<Document> documents =
                documentRepository
                        .findAllByOwnerIdOrderByCreatedAtDesc(1L);

        assertThat(documents)
                .extracting(Document::getOriginalName)
                .containsExactly(
                        "third.pdf",
                        "second.pdf",
                        "first.pdf"
                );
    }

    // 4. Find a document using its ID and owner ID
    @Test
    @DisplayName("should find a document using its ID and owner ID")
    void shouldFindDocumentByIdAndOwnerId() {

        Document savedDocument =
                documentRepository.saveAndFlush(
                        createDocument(1L, "passport.pdf")
                );

        Optional<Document> result =
                documentRepository.findByIdAndOwnerId(
                        savedDocument.getId(),
                        1L
                );

        assertThat(result).isPresent();

        assertThat(result.get().getOriginalName())
                .isEqualTo("passport.pdf");
    }

    // 5. Prevent another owner from accessing the document
    @Test
    @DisplayName("should prevent another owner from accessing the document")
    void shouldNotFindDocumentWhenOwnerIdDoesNotMatch() {

        Document savedDocument =
                documentRepository.saveAndFlush(
                        createDocument(1L, "passport.pdf")
                );

        Optional<Document> result =
                documentRepository.findByIdAndOwnerId(
                        savedDocument.getId(),
                        2L
                );

        assertThat(result).isEmpty();
    }

    // 6. Return empty when document does not exist
    @Test
    @DisplayName("should return empty when document does not exist")
    void shouldReturnEmptyWhenDocumentDoesNotExist() {

        Optional<Document> result =
                documentRepository.findByIdAndOwnerId(
                        999999L,
                        1L
                );

        assertThat(result).isEmpty();
    }

    // 7. Return empty list when owner has no documents
    @Test
    @DisplayName("should return empty list when owner has no documents")
    void shouldReturnEmptyListWhenOwnerHasNoDocuments() {

        List<Document> documents =
                documentRepository
                        .findAllByOwnerIdOrderByCreatedAtDesc(999L);

        assertThat(documents).isEmpty();
    }

    // 8. Delete a document
    @Test
    @DisplayName("should delete a document successfully")
    void shouldDeleteDocument() {

        Document savedDocument =
                documentRepository.saveAndFlush(
                        createDocument(1L, "passport.pdf")
                );

        documentRepository.delete(savedDocument);
        documentRepository.flush();

        Optional<Document> result =
                documentRepository.findById(savedDocument.getId());

        assertThat(result).isEmpty();
    }
}
