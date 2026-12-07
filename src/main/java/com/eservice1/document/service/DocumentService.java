package com.eservice1.document.service;

import com.eservice1.common.exception.InvalidOperationException;
import com.eservice1.common.exception.ResourceNotFoundException;
import com.eservice1.document.dto.DocumentRequest;
import com.eservice1.document.entity.RequiredDocument;
import com.eservice1.document.repository.RequiredDocumentRepository;
import com.eservice1.service.entity.PortalService;
import com.eservice1.service.repository.PortalServiceRepository;
import com.eservice1.submission.repository.CustomerRequestRepository;
import com.eservice1.submission.repository.UploadedDocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DocumentService {

    private final RequiredDocumentRepository documentRepository;
    private final PortalServiceRepository serviceRepository;
    private final CustomerRequestRepository requestRepository;
    private final UploadedDocumentRepository uploadedDocumentRepository;

    public DocumentService(
            RequiredDocumentRepository documentRepository,
            PortalServiceRepository serviceRepository,
            CustomerRequestRepository requestRepository,
            UploadedDocumentRepository uploadedDocumentRepository) {

        this.documentRepository = documentRepository;
        this.serviceRepository = serviceRepository;
        this.requestRepository = requestRepository;
        this.uploadedDocumentRepository = uploadedDocumentRepository;
    }

    /**
     * Backward-compatible overload accepting a RequiredDocument entity.
     */
    @Transactional
    public RequiredDocument addDocument(
            Long serviceId,
            RequiredDocument document) {

        DocumentRequest request = new DocumentRequest();
        request.setDocumentName(document.getDocumentName());
        request.setMandatory(document.getMandatory());
        request.setActive(document.getActive());
        request.setDisplayOrder(document.getDisplayOrder());
        return addDocument(serviceId, request);
    }

    @Transactional
    public RequiredDocument addDocument(
            Long serviceId,
            DocumentRequest request) {

        PortalService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found."));

        String trimmedName = request.getDocumentName() != null
                ? request.getDocumentName().trim()
                : "";
        if (trimmedName.isBlank()) {
            throw new InvalidOperationException("Document name cannot be empty.");
        }

        if (documentRepository.existsByService_IdAndDocumentNameIgnoreCase(serviceId, trimmedName)) {
            throw new InvalidOperationException("Document already exists.");
        }

        List<RequiredDocument> existing = documentRepository
                .findByServiceIdOrderByDisplayOrderAscIdAsc(serviceId);
        int nextOrder = existing.stream()
                .mapToInt(d -> d.getDisplayOrder() != null ? d.getDisplayOrder() : 0)
                .max()
                .orElse(-1) + 1;

        RequiredDocument document = new RequiredDocument();
        document.setDocumentName(trimmedName);
        document.setMandatory(request.getMandatory() != null ? request.getMandatory() : true);
        document.setActive(request.getActive() != null ? request.getActive() : true);
        document.setDisplayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : nextOrder);
        document.setService(service);

        return documentRepository.save(document);
    }

    @Transactional
    public RequiredDocument updateDocument(
            Long serviceId,
            Long documentId,
            DocumentRequest request) {

        RequiredDocument document = getOwnedDocument(serviceId, documentId);

        String trimmedName = request.getDocumentName() != null
                ? request.getDocumentName().trim()
                : "";
        if (trimmedName.isBlank()) {
            throw new InvalidOperationException("Document name cannot be empty.");
        }

        if (documentRepository.existsByService_IdAndDocumentNameIgnoreCaseAndIdNot(
                serviceId, trimmedName, documentId)) {
            throw new InvalidOperationException("Document with this name already exists.");
        }

        // Preserve historical uploaded_documents records untouched; only update configuration.
        document.setDocumentName(trimmedName);
        if (request.getMandatory() != null) {
            document.setMandatory(request.getMandatory());
        }
        if (request.getActive() != null) {
            document.setActive(request.getActive());
        }
        if (request.getDisplayOrder() != null) {
            document.setDisplayOrder(request.getDisplayOrder());
        }

        return documentRepository.save(document);
    }

    /**
     * Safely deletes a document configuration if unreferenced by existing requests.
     * If existing customer requests or uploaded files reference this service/document,
     * disables the document instead to preserve historical records.
     */
    @Transactional
    public Map<String, Object> deleteDocument(Long serviceId, Long documentId) {
        RequiredDocument document = getOwnedDocument(serviceId, documentId);

        boolean referencedByRequests = requestRepository.existsByService_Id(serviceId)
                || uploadedDocumentRepository.existsUploadedForServiceAndDocumentName(
                serviceId, document.getDocumentName());

        Map<String, Object> result = new HashMap<>();
        if (referencedByRequests) {
            document.setActive(false);
            RequiredDocument saved = documentRepository.save(document);
            result.put("deleted", false);
            result.put("disabled", true);
            result.put("message", "Document is referenced by existing customer requests and was disabled instead of deleted.");
            result.put("document", saved);
            return result;
        }

        documentRepository.delete(document);
        result.put("deleted", true);
        result.put("disabled", false);
        result.put("message", "Document deleted successfully.");
        return result;
    }

    @Transactional
    public List<RequiredDocument> reorderDocuments(Long serviceId, List<Long> orderedDocumentIds) {
        if (!serviceRepository.existsById(serviceId)) {
            throw new ResourceNotFoundException("Service not found.");
        }
        if (orderedDocumentIds == null || orderedDocumentIds.isEmpty()) {
            return getDocuments(serviceId);
        }

        List<RequiredDocument> existing = documentRepository
                .findByServiceIdOrderByDisplayOrderAscIdAsc(serviceId);
        Map<Long, RequiredDocument> byId = new HashMap<>();
        for (RequiredDocument doc : existing) {
            byId.put(doc.getId(), doc);
        }

        List<RequiredDocument> reordered = new ArrayList<>();
        int index = 0;
        for (Long docId : orderedDocumentIds) {
            RequiredDocument doc = byId.remove(docId);
            if (doc == null) {
                throw new InvalidOperationException("Document ID " + docId + " does not belong to this service.");
            }
            doc.setDisplayOrder(index++);
            reordered.add(doc);
        }

        // Preserve any documents not included in the input at the end in existing order
        for (RequiredDocument remaining : existing) {
            if (byId.containsKey(remaining.getId())) {
                remaining.setDisplayOrder(index++);
                reordered.add(remaining);
            }
        }

        return documentRepository.saveAll(reordered);
    }

    public List<RequiredDocument> getDocuments(Long serviceId) {
        return documentRepository.findByServiceIdOrderByDisplayOrderAscIdAsc(serviceId);
    }

    public List<RequiredDocument> getActiveDocuments(Long serviceId) {
        return documentRepository.findByServiceIdAndActiveTrueOrderByDisplayOrderAscIdAsc(serviceId);
    }

    private RequiredDocument getOwnedDocument(Long serviceId, Long documentId) {
        RequiredDocument document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Required document not found."));
        if (document.getService() == null || !serviceId.equals(document.getService().getId())) {
            throw new InvalidOperationException("Document does not belong to this service.");
        }
        return document;
    }
}
