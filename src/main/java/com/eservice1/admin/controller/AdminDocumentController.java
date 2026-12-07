package com.eservice1.admin.controller;

import com.eservice1.document.dto.DocumentRequest;
import com.eservice1.document.entity.RequiredDocument;
import com.eservice1.document.service.DocumentService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/services")
@PreAuthorize("hasAuthority('OWNER')")
public class AdminDocumentController {

    private final DocumentService documentService;

    public AdminDocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping("/{serviceId}/documents")
    public RequiredDocument addDocument(
            @PathVariable Long serviceId,
            @Valid @RequestBody DocumentRequest document) {

        return documentService.addDocument(serviceId, document);
    }

    @GetMapping("/{serviceId}/documents")
    public List<RequiredDocument> getDocuments(
            @PathVariable Long serviceId) {

        return documentService.getDocuments(serviceId);
    }

    @PutMapping("/{serviceId}/documents/{documentId}")
    public RequiredDocument updateDocument(
            @PathVariable Long serviceId,
            @PathVariable Long documentId,
            @Valid @RequestBody DocumentRequest document) {

        return documentService.updateDocument(serviceId, documentId, document);
    }

    @DeleteMapping("/{serviceId}/documents/{documentId}")
    public Map<String, Object> deleteDocument(
            @PathVariable Long serviceId,
            @PathVariable Long documentId) {

        return documentService.deleteDocument(serviceId, documentId);
    }

    @PutMapping("/{serviceId}/documents/reorder")
    public List<RequiredDocument> reorderDocuments(
            @PathVariable Long serviceId,
            @RequestBody List<Long> orderedDocumentIds) {

        return documentService.reorderDocuments(serviceId, orderedDocumentIds);
    }
}
