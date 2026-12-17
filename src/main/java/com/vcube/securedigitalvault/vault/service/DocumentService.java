package com.vcube.securedigitalvault.vault.service;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.vcube.securedigitalvault.user.service.UserService;
import com.vcube.securedigitalvault.vault.dto.DocumentResponse;
import com.vcube.securedigitalvault.vault.entity.Document;
import com.vcube.securedigitalvault.vault.repository.DocumentRepository;
import com.vcube.securedigitalvault.vault.storage.FileStorageService;
import com.vcube.securedigitalvault.vault.storage.FileStorageService.StoredFile;
import com.vcube.securedigitalvault.vault.storage.FileValidationService;
import com.vcube.securedigitalvault.vault.storage.ValidatedFile;

@Service
public class DocumentService {
	private final DocumentRepository documentRepository;
	private final FileValidationService fileValidationService;
	private final FileStorageService fileStorageService;
	private final UserService userService;

//	Constructor injection
	public DocumentService(DocumentRepository documentRepository, FileValidationService fileValidationService,
			FileStorageService fileStorageService, UserService userService) {
		super();
		this.documentRepository = documentRepository;
		this.fileValidationService = fileValidationService;
		this.fileStorageService = fileStorageService;
		this.userService = userService;
	}

	// Upload document
	public DocumentResponse uploadDocument(Long ownerId, MultipartFile file) {

		// Verify that the owner exists
//		if it didn't exist an exception is thrown
		userService.getUserById(ownerId);

		// Validate uploaded file
		ValidatedFile validatedFile = fileValidationService.validate(file);

		// Store the physical file
		StoredFile storedFile = fileStorageService.store(ownerId, file, validatedFile);

		try {
			// Create document metadata
			Document document = new Document();

			document.setOwnerId(ownerId);
			document.setOriginalName(validatedFile.originalName());
			document.setStoredName(storedFile.storedName());
			document.setContentType(validatedFile.contentType());
			document.setFileSize(file.getSize());
			document.setStoragePath(storedFile.relativePath());

			// Save metadata in MySQL
			Document savedDocument = documentRepository.save(document);

			return mapToResponse(savedDocument);

		} catch (RuntimeException ex) {

			// If saving metadata fails, remove the already stored file
			try {
				fileStorageService.delete(storedFile.relativePath());
			} catch (RuntimeException cleanupException) {
				ex.addSuppressed(cleanupException);
			}

			throw ex;
		}
	}

	// Get all documents belonging to a user
	public List<DocumentResponse> getDocumentsByOwner(Long ownerId) {

		userService.getUserById(ownerId);

		return documentRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId).stream().map(this::mapToResponse)
				.toList();
	}

	// Get document metadata
	public DocumentResponse getDocumentById(Long id, Long ownerId) {

		Document document = findOwnedDocument(id, ownerId);

		return mapToResponse(document);
	}

	// Prepare a document for download
	public DownloadedDocument downloadDocument(Long id, Long ownerId) {

		Document document = findOwnedDocument(id, ownerId);

		Resource resource = fileStorageService.loadAsResource(document.getStoragePath());

		return new DownloadedDocument(resource, document.getOriginalName(), document.getContentType(),
				document.getFileSize());
	}

	// Delete a document
	public void deleteDocument(Long id, Long ownerId) {

		Document document = findOwnedDocument(id, ownerId);

		// Delete metadata from database first
		documentRepository.delete(document);

		// Then remove the physical file
		try {
			fileStorageService.delete(document.getStoragePath());

		} catch (RuntimeException ex) {

			// The database record is already deleted.
			// Log this failure in a production implementation.
			System.err.println("Could not remove orphaned file: " + document.getStoragePath());
		}
	}

	// Find a document only when it belongs to the supplied owner
	private Document findOwnedDocument(Long id, Long ownerId) {

		return documentRepository.findByIdAndOwnerId(id, ownerId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
	}

	// DTO Mapping
	private DocumentResponse mapToResponse(Document document) {

		DocumentResponse response = new DocumentResponse();

		response.setId(document.getId());
		response.setOriginalName(document.getOriginalName());
		response.setContentType(document.getContentType());
		response.setFileSize(document.getFileSize());
		response.setCreatedAt(document.getCreatedAt());

		return response;
	}

	// Result object used by the controller during download
	public record DownloadedDocument(Resource resource, String originalName, String contentType, long fileSize) {
	}

}
