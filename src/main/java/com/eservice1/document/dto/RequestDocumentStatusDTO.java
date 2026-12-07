package com.eservice1.document.dto;

import com.eservice1.submission.entity.UploadedDocument;

import java.util.ArrayList;
import java.util.List;

public class RequestDocumentStatusDTO {

    private Long requiredDocumentId;
    private String documentName;
    private boolean mandatory;
    private boolean active;
    private Integer displayOrder;
    private String status; // UPLOADED, PENDING, OPTIONAL_SKIPPED
    private List<UploadedDocument> uploadedDocuments = new ArrayList<>();

    public Long getRequiredDocumentId() {
        return requiredDocumentId;
    }

    public void setRequiredDocumentId(Long requiredDocumentId) {
        this.requiredDocumentId = requiredDocumentId;
    }

    public String getDocumentName() {
        return documentName;
    }

    public void setDocumentName(String documentName) {
        this.documentName = documentName;
    }

    public boolean isMandatory() {
        return mandatory;
    }

    public void setMandatory(boolean mandatory) {
        this.mandatory = mandatory;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<UploadedDocument> getUploadedDocuments() {
        return uploadedDocuments;
    }

    public void setUploadedDocuments(List<UploadedDocument> uploadedDocuments) {
        this.uploadedDocuments = uploadedDocuments;
    }
}
