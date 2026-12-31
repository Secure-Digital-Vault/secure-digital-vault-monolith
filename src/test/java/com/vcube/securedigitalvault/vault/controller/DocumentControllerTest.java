
package com.vcube.securedigitalvault.vault.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.vcube.securedigitalvault.vault.dto.DocumentResponse;
import com.vcube.securedigitalvault.vault.service.DocumentService;
import com.vcube.securedigitalvault.vault.service.DocumentService.DownloadedDocument;

@WebMvcTest(DocumentController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    private DocumentResponse createDocumentResponse() {

        DocumentResponse response = new DocumentResponse();
        response.setId(1L);
        response.setOriginalName("passport.pdf");
        response.setContentType("application/pdf");
        response.setFileSize(1024L);

        return response;
    }

    @Test
    @DisplayName("Should upload a document and return 201 Created")
    void shouldUploadDocument() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "passport.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "Sample PDF content".getBytes(StandardCharsets.UTF_8)
        );

        DocumentResponse response = createDocumentResponse();

        when(documentService.uploadDocument(eq(1L), any()))
                .thenReturn(response);

        mockMvc.perform(multipart("/api/documents")
                .file(file)
                .param("ownerId", "1"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.originalName").value("passport.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.fileSize").value(1024));

        verify(documentService).uploadDocument(eq(1L), any());
    }

    @Test
    @DisplayName("Should return 400 Bad Request when ownerId is missing during upload")
    void shouldRejectUploadWhenOwnerIdIsMissing() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "passport.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "Sample PDF content".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/documents")
                .file(file))
                .andExpect(status().isBadRequest());
        
        verify(documentService, never()).uploadDocument(eq(1L), any());
    }

    @Test
    @DisplayName("Should return all documents belonging to an owner")
    void shouldGetDocumentsByOwner() throws Exception {

        DocumentResponse response = createDocumentResponse();

        when(documentService.getDocumentsByOwner(1L))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/documents")
                .param("ownerId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].originalName").value("passport.pdf"));

        verify(documentService).getDocumentsByOwner(1L);
    }

    @Test
    @DisplayName("Should retrieve document metadata by ID and owner ID")
    void shouldGetDocumentById() throws Exception {

        DocumentResponse response = createDocumentResponse();

        when(documentService.getDocumentById(1L, 1L))
                .thenReturn(response);

        mockMvc.perform(get("/api/documents/1")
                .param("ownerId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.originalName").value("passport.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"));

        verify(documentService).getDocumentById(1L, 1L);
    }

    @Test
    @DisplayName("Should download a document with the correct response headers")
    void shouldDownloadDocument() throws Exception {

        ByteArrayResource resource = new ByteArrayResource(
                "Sample PDF content".getBytes(StandardCharsets.UTF_8)
        );

        DownloadedDocument downloadedDocument = new DownloadedDocument(
                resource,
                "passport.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                18L
        );

        when(documentService.downloadDocument(1L, 1L))
                .thenReturn(downloadedDocument);

        mockMvc.perform(get("/api/documents/1/download")
                .param("ownerId", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Length", "18"))
                .andExpect(header().exists("Content-Disposition"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Cache-Control"));

        verify(documentService).downloadDocument(1L, 1L);
    }

    @Test
    @DisplayName("Should delete a document and return 204 No Content")
    void shouldDeleteDocument() throws Exception {

        mockMvc.perform(delete("/api/documents/1")
                .param("ownerId", "1"))
                .andExpect(status().isNoContent());

        verify(documentService).deleteDocument(1L, 1L);
    }

    @Test
    @DisplayName("Should return 400 Bad Request when ownerId is missing during deletion")
    void shouldRejectDeleteWhenOwnerIdIsMissing() throws Exception {

        mockMvc.perform(delete("/api/documents/1"))
                .andExpect(status().isBadRequest());
        
        verify(documentService, never()).deleteDocument(1L, 1L);
    }
}
