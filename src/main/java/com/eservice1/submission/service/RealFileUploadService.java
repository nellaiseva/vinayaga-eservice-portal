package com.eservice1.submission.service;

import com.eservice1.storage.StorageService;
import com.eservice1.submission.entity.CustomerRequest;
import com.eservice1.submission.entity.RequestStatus;
import com.eservice1.submission.entity.UploadedDocument;
import com.eservice1.submission.repository.CustomerRequestRepository;
import com.eservice1.submission.repository.UploadedDocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.eservice1.common.exception.InvalidOperationException;
import com.eservice1.common.exception.ResourceNotFoundException;

import java.util.Set;
import org.springframework.beans.factory.annotation.Value;

@Service
public class RealFileUploadService {

    private final UploadedDocumentRepository documentRepository;
    private final CustomerRequestRepository requestRepository;
    private final StorageService storageService;

    @Value("${file.max-size}")
    private long maxFileSize;

    public RealFileUploadService(
            UploadedDocumentRepository documentRepository,
            CustomerRequestRepository requestRepository,
            StorageService storageService) {

        this.documentRepository = documentRepository;
        this.requestRepository = requestRepository;
        this.storageService = storageService;
    }

    public UploadedDocument uploadFile(
            Long requestId,
            String documentName,
            MultipartFile file,
            boolean isResult) throws IOException {
        return uploadFile(requestId, documentName, documentName, file, isResult);
    }

    public UploadedDocument uploadFile(
            Long requestId,
            String documentName,
            String documentType,
            MultipartFile file,
            boolean isResult) throws IOException {

        CustomerRequest request =
                requestRepository.findById(requestId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Request not found."
                                )
                        );
        if (request.getStatus() == RequestStatus.COMPLETED) {
            throw new InvalidOperationException(
                    "Cannot upload documents for a completed request."
            );
        }
        if (file.isEmpty()) {
            throw new InvalidOperationException(
                    "Please select a file."
            );
        }
        if (file.getSize() > maxFileSize) {
            throw new InvalidOperationException(
                    "Maximum file size is 30 MB."
            );
        }
        Set<String> allowedTypes = Set.of(
                "application/pdf",
                "image/jpeg",
                "image/png",
                "image/jpg",
                "image/heic",
                "image/heif"
        );
        if (!allowedTypes.contains(file.getContentType())) {
            throw new InvalidOperationException(
                    "Unsupported file type."
            );
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()
                || originalFilename.contains("..")
                || originalFilename.contains("/")
                || originalFilename.contains("\\")) {
            throw new InvalidOperationException(
                    "Invalid file name."
            );
        }
        int dotIndex = originalFilename.lastIndexOf('.');
        String ext = dotIndex >= 0 ? originalFilename.substring(dotIndex + 1).toLowerCase() : "";
        Set<String> allowedExtensions = Set.of("pdf", "jpg", "jpeg", "png", "heic", "heif");
        if (!allowedExtensions.contains(ext)) {
            throw new InvalidOperationException(
                    "Unsupported file type."
            );
        }
        if (documentName == null || documentName.isBlank()) {
            throw new InvalidOperationException(
                    "Document name cannot be empty."
            );
        }

        String resolvedType = (documentType != null && !documentType.isBlank())
                ? documentType.trim()
                : documentName.trim();

        String objectPath = storageService.upload(file, requestId);
        UploadedDocument document = new UploadedDocument();

        document.setDocumentName(documentName.trim());
        document.setDocumentType(resolvedType);
        document.setFileName(file.getOriginalFilename());
        document.setFilePath(objectPath);
        document.setRequest(request);
        document.setResultDocument(isResult);

        return documentRepository.save(document);
    }

    public UploadedDocument getDocument(Long documentId) {
        return documentRepository.findById(documentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Document not found."
                        )
                );
    }

    public byte[] downloadDocument(Long documentId) {
        UploadedDocument document =
                documentRepository.findById(documentId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Document not found."
                                )
                        );

        if (document.getFilePath() != null) {
            File localFile = new File(document.getFilePath());
            if (localFile.exists() && localFile.isFile()) {
                try {
                    return Files.readAllBytes(Path.of(document.getFilePath()));
                } catch (IOException e) {
                    throw new RuntimeException("Failed to read file", e);
                }
            }
        }

        return storageService.download(
                document.getFilePath()
        );
    }
}
