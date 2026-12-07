package com.eservice1.document.dto;

import com.eservice1.submission.entity.UploadedDocument;

import java.util.ArrayList;
import java.util.List;

public class RequestDocumentStatusSummaryDTO {

    private Long requestId;
    private Long serviceId;
    private int totalActiveDocuments;
    private int uploadedCount;
    private int pendingMandatoryCount;
    private int skippedOptionalCount;
    private List<RequestDocumentStatusDTO> documents = new ArrayList<>();
    private List<UploadedDocument> historicalOrAdditionalDocuments = new ArrayList<>();

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public void setServiceId(Long serviceId) {
        this.serviceId = serviceId;
    }

    public int getTotalActiveDocuments() {
        return totalActiveDocuments;
    }

    public void setTotalActiveDocuments(int totalActiveDocuments) {
        this.totalActiveDocuments = totalActiveDocuments;
    }

    public int getUploadedCount() {
        return uploadedCount;
    }

    public void setUploadedCount(int uploadedCount) {
        this.uploadedCount = uploadedCount;
    }

    public int getPendingMandatoryCount() {
        return pendingMandatoryCount;
    }

    public void setPendingMandatoryCount(int pendingMandatoryCount) {
        this.pendingMandatoryCount = pendingMandatoryCount;
    }

    public int getSkippedOptionalCount() {
        return skippedOptionalCount;
    }

    public void setSkippedOptionalCount(int skippedOptionalCount) {
        this.skippedOptionalCount = skippedOptionalCount;
    }

    public List<RequestDocumentStatusDTO> getDocuments() {
        return documents;
    }

    public void setDocuments(List<RequestDocumentStatusDTO> documents) {
        this.documents = documents;
    }

    public List<UploadedDocument> getHistoricalOrAdditionalDocuments() {
        return historicalOrAdditionalDocuments;
    }

    public void setHistoricalOrAdditionalDocuments(List<UploadedDocument> historicalOrAdditionalDocuments) {
        this.historicalOrAdditionalDocuments = historicalOrAdditionalDocuments;
    }
}
