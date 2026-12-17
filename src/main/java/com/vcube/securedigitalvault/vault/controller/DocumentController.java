package com.vcube.securedigitalvault.vault.controller;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.vcube.securedigitalvault.vault.dto.DocumentResponse;
import com.vcube.securedigitalvault.vault.service.DocumentService;
import com.vcube.securedigitalvault.vault.service.DocumentService.DownloadedDocument;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {
	private final DocumentService documentService;

	public DocumentController(DocumentService documentService) {
		this.documentService = documentService;
	}

	// Upload document
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
//	'consumes' specifies the request’s expected Content-Type
//	If a request uses a different content type, Spring may reject it as unsupported
//	The method can access uploaded files and other fields using parameters such as MultipartFile, @RequestParam, or @RequestPart
	public ResponseEntity<DocumentResponse> uploadDocument(@RequestParam("ownerId") Long ownerId,
			@RequestParam("file") MultipartFile file) {

		DocumentResponse response = documentService.uploadDocument(ownerId, file);

		URI location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/documents/{id}")
				.buildAndExpand(response.getId()).toUri();

		return ResponseEntity.created(location).body(response);
	}

	// Get all documents belonging to a user
	@GetMapping
	public ResponseEntity<List<DocumentResponse>> getDocuments(@RequestParam Long ownerId) {

		return ResponseEntity.ok(documentService.getDocumentsByOwner(ownerId));
	}

	// Get document metadata
	@GetMapping("/{id}")
	public ResponseEntity<DocumentResponse> getDocumentById(@PathVariable Long id, @RequestParam Long ownerId) {

		return ResponseEntity.ok(documentService.getDocumentById(id, ownerId));
	}

	// Download document
	@GetMapping("/{id}/download")
	public ResponseEntity<Resource> downloadDocument(@PathVariable Long id, @RequestParam Long ownerId) {

		DownloadedDocument document = documentService.downloadDocument(id, ownerId);

		ContentDisposition contentDisposition = ContentDisposition.attachment()
				.filename(document.originalName(), StandardCharsets.UTF_8).build();

		return ResponseEntity.ok().contentType(MediaType.parseMediaType(document.contentType()))
				.contentLength(document.fileSize())
				.header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
				.header("X-Content-Type-Options", "nosniff").cacheControl(CacheControl.noStore())
				.body(document.resource());
	}

	// Delete document
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteDocument(@PathVariable Long id, @RequestParam Long ownerId) {

		documentService.deleteDocument(id, ownerId);

		return ResponseEntity.noContent().build();
	}

}
