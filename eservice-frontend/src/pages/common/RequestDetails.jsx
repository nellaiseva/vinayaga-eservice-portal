import { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import axios from "axios";
import { API_URL } from "../../config";
import "./RequestDetails.css";
import LoadingScreen from "../../components/LoadingScreen";
import DeleteConfirmationModal from "../../components/DeleteConfirmationModal";
function RequestDetails() {

    const { id } = useParams();

    const [request,
        setRequest] =
        useState(null);

    const [loading, setLoading] = useState(true);

    const [documents, setDocuments] =
        useState([]);
    const [requiredDocuments, setRequiredDocuments] = useState([]);
    const [documentStatusSummary, setDocumentStatusSummary] = useState(null);
    const [uploadingDocKey, setUploadingDocKey] = useState(null);
    const [uploadActionError, setUploadActionError] = useState("");
    const [uploadActionSuccess, setUploadActionSuccess] = useState("");
    const [documentToDelete, setDocumentToDelete] = useState(null);
    const [isDeleting, setIsDeleting] = useState(false);
    const [deleteError, setDeleteError] = useState("");
    const [employeeRequestMeta, setEmployeeRequestMeta] = useState(null);
    const [previewDoc, setPreviewDoc] = useState(null);
    const customerDocuments = (documents || []).filter(
        doc => !doc.resultDocument
    );

    const resultDocuments = (documents || []).filter(
        doc => doc.resultDocument
    );

    const [formResponses,
        setFormResponses] =
        useState([]);

    const MAX_FILE_SIZE = 20 * 1024 * 1024; // 20 MB
    const ALLOWED_EXTENSIONS = [".pdf", ".jpg", ".jpeg", ".png", ".heic", ".heif"];
    const ALLOWED_MIME_TYPES = [
        "application/pdf",
        "image/jpeg",
        "image/png",
        "image/jpg",
        "image/heic",
        "image/heif"
    ];

    const validateUploadFile = (file) => {
        if (!file) return "Please select a file.";
        if (file.size > MAX_FILE_SIZE) {
            return "File size exceeds maximum allowed limit of 20 MB.";
        }
        const lowerName = file.name ? file.name.toLowerCase() : "";
        const matchesExt = ALLOWED_EXTENSIONS.some(ext => lowerName.endsWith(ext));
        const matchesType = file.type ? ALLOWED_MIME_TYPES.includes(file.type.toLowerCase()) : true;
        if (!matchesExt || !matchesType) {
            return "Unsupported file type. Please upload PDF, JPG, PNG, or HEIC.";
        }
        return null;
    };

    const reloadCustomerDocuments = async () => {
        const token = localStorage.getItem("token");
        const [customerRes, resultRes, statusRes] = await Promise.all([
            axios.get(`${API_URL}/documents/request/${id}`, {
                headers: { Authorization: `Bearer ${token}` }
            }),
            axios.get(`${API_URL}/documents/request/${id}/results`, {
                headers: { Authorization: `Bearer ${token}` }
            }),
            axios.get(`${API_URL}/documents/request/${id}/status`, {
                headers: { Authorization: `Bearer ${token}` }
            }).catch(() => ({ data: null }))
        ]);
        setDocuments([
            ...(customerRes.data || []),
            ...(resultRes.data || [])
        ]);
        if (statusRes?.data) {
            setDocumentStatusSummary(statusRes.data);
        }
    };

    useEffect(() => {

        const token =
            localStorage.getItem("token");
        const role = localStorage.getItem("role");

        const loadData = async () => {

            try {

                setLoading(true);

                const [
                    requestRes,
                    formResponse,
                    customerRes,
                    resultRes,
                    statusRes,
                    empMetaRes
                ] = await Promise.all([

                    axios.get(
                        `${API_URL}/requests/${id}`,
                        {
                            headers: {
                                Authorization:
                                    `Bearer ${token}`
                            }
                        }
                    ),

                    axios.get(
                        `${API_URL}/service-form-responses/request/${id}`,
                        {
                            headers: {
                                Authorization:
                                    `Bearer ${token}`
                            }
                        }
                    ),

                    axios.get(
                        `${API_URL}/documents/request/${id}`,
                        {
                            headers: {
                                Authorization:
                                    `Bearer ${token}`
                            }
                        }
                    ),

                    axios.get(
                        `${API_URL}/documents/request/${id}/results`,
                        {
                            headers: {
                                Authorization:
                                    `Bearer ${token}`
                            }
                        }
                    ),

                    axios.get(
                        `${API_URL}/documents/request/${id}/status`,
                        {
                            headers: {
                                Authorization:
                                    `Bearer ${token}`
                            }
                        }
                    ).catch(() => ({ data: null })),

                    (role === "EMPLOYEE" || role === "OWNER")
                        ? axios.get(
                            `${API_URL}/employee/requests/${id}`,
                            {
                                headers: {
                                    Authorization:
                                        `Bearer ${token}`
                                }
                            }
                        ).catch(() => ({ data: null }))
                        : Promise.resolve({ data: null })

                ]);

                setRequest(requestRes.data);
                setFormResponses(formResponse.data);

                setDocuments([
                    ...customerRes.data,
                    ...resultRes.data
                ]);

                if (statusRes?.data) {
                    setDocumentStatusSummary(statusRes.data);
                }
                if (empMetaRes?.data) {
                    setEmployeeRequestMeta(empMetaRes.data);
                }

                if (requestRes.data?.service?.id) {
                    try {
                        const reqDocsRes = await axios.get(
                            `${API_URL}/services/${requestRes.data.service.id}/documents`
                        );
                        setRequiredDocuments(reqDocsRes.data || []);
                    } catch {
                        setRequiredDocuments([]);
                    }
                }

            } catch (error) {

                console.error(error);

            } finally {

                setLoading(false);

            }

        };

        loadData();

    }, [id]);
    console.log("All documents:", documents);
    console.log("Customer docs:", customerDocuments);
    console.log("Result docs:", resultDocuments);
    const downloadDocument = async (documentId, fileName) => {

        try {

            const token =
                localStorage.getItem("token");

            const response = await axios.get(
                `${API_URL}/documents/download/${documentId}`,
                {
                    headers: {
                        Authorization:
                            `Bearer ${token}`
                    },
                    responseType: "blob"
                }
            );

            const blob = new Blob(
                [response.data],
                {
                    type:
                        response.headers["content-type"] ||
                        "application/octet-stream"
                }
            );

            const url =
                window.URL.createObjectURL(blob);

            const link =
                document.createElement("a");

            link.href = url;

            link.download =
                fileName || "document";

            document.body.appendChild(link);

            link.click();

            link.remove();

            window.URL.revokeObjectURL(url);

        } catch (error) {

            console.error(
                "Document download failed:",
                error
            );

            alert(
                "Failed to download document."
            );
        }
    };

    const previewDocument = async (documentId, fileName, docTitle) => {
        try {
            const token = localStorage.getItem("token");
            const response = await axios.get(
                `${API_URL}/documents/preview/${documentId}`,
                {
                    headers: {
                        Authorization: `Bearer ${token}`
                    },
                    responseType: "blob"
                }
            );
            const contentType = response.headers["content-type"] || "application/octet-stream";
            const blob = new Blob([response.data], { type: contentType });
            const url = window.URL.createObjectURL(blob);
            setPreviewDoc({
                id: documentId,
                url,
                contentType,
                fileName: fileName || "document",
                title: docTitle || fileName || "Document Preview"
            });
        } catch (error) {
            console.error("Document preview failed:", error);
            alert("Failed to preview document.");
        }
    };

    const closePreview = () => {
        if (previewDoc?.url) {
            window.URL.revokeObjectURL(previewDoc.url);
        }
        setPreviewDoc(null);
    };

    const loggedInPhone = localStorage.getItem("customerPhone") || localStorage.getItem("phoneNumber");
    const loggedInEmployeeId = localStorage.getItem("employeeId");
    const userRole = localStorage.getItem("role");
    const isOwningCustomer = Boolean(userRole === "CUSTOMER" && loggedInPhone && request && loggedInPhone === request.phoneNumber);
    const canDeleteCustomerDocs = (userRole === "OWNER") || isOwningCustomer;
    const canCustomerUploadLater = isOwningCustomer && request?.status !== "COMPLETED";
    const isAssignedToLoggedInEmployee = Boolean(
        userRole === "EMPLOYEE"
        && employeeRequestMeta?.assignedEmployeeId
        && loggedInEmployeeId
        && String(employeeRequestMeta.assignedEmployeeId) === String(loggedInEmployeeId)
    );

    const isUploadedLater = (doc) => {
        if (!doc?.uploadedAt || !request?.createdAt) return false;
        const uploadedTime = new Date(doc.uploadedAt).getTime();
        const createdTime = new Date(request.createdAt).getTime();
        return uploadedTime - createdTime > 2 * 60 * 1000;
    };

    const normalizeDocKey = (val) => (val || "").trim().toLowerCase();

    const matchedUploadIds = new Set();
    const documentChecklist = documentStatusSummary?.documents
        ? documentStatusSummary.documents.map(item => {
            const mappedStatus = item.status === "PENDING"
                ? "MISSING_PENDING"
                : item.status === "UPLOADED"
                    ? "UPLOADED"
                    : "OPTIONAL_SKIPPED";
            return {
                reqDoc: {
                    id: item.requiredDocumentId,
                    documentName: item.documentName,
                    mandatory: item.mandatory,
                    active: item.active,
                    displayOrder: item.displayOrder
                },
                isMandatory: item.mandatory !== false,
                uploads: item.uploadedDocuments || [],
                status: mappedStatus
            };
        })
        : (requiredDocuments || []).filter(reqDoc => reqDoc.active !== false).map(reqDoc => {
            const targetKey = normalizeDocKey(reqDoc.documentName);
            const matches = customerDocuments.filter(upDoc => {
                const upType = normalizeDocKey(upDoc.documentType || upDoc.documentName);
                const upName = normalizeDocKey(upDoc.documentName);
                const isNumberedSuffix = upName.startsWith(`${targetKey} `)
                    && /^\d+$/.test(upName.slice(targetKey.length + 1).trim());
                const isMatch = upType === targetKey || upName === targetKey || isNumberedSuffix;
                if (isMatch) {
                    matchedUploadIds.add(upDoc.id);
                }
                return isMatch;
            });

            const isMandatory = reqDoc.mandatory !== false;
            let status = "OPTIONAL_SKIPPED";
            if (matches.length > 0) {
                status = "UPLOADED";
            } else if (isMandatory) {
                status = "MISSING_PENDING";
            }

            return {
                reqDoc,
                isMandatory,
                uploads: matches,
                status
            };
        });

    const extraOrHistoricalDocuments = documentStatusSummary?.historicalOrAdditionalDocuments
        ? documentStatusSummary.historicalOrAdditionalDocuments
        : customerDocuments.filter(doc => !matchedUploadIds.has(doc.id));

    const pendingMandatoryCount = documentStatusSummary
        ? documentStatusSummary.pendingMandatoryCount
        : documentChecklist.filter(item => item.status === "MISSING_PENDING").length;

    const handleLateUpload = async (reqDocName, file, existingCount) => {
        if (!file) return;
        setUploadActionError("");
        setUploadActionSuccess("");

        const validationErr = validateUploadFile(file);
        if (validationErr) {
            setUploadActionError(validationErr);
            return;
        }

        try {
            setUploadingDocKey(`late-${reqDocName}`);
            const token = localStorage.getItem("token");
            const formData = new FormData();
            formData.append("file", file);
            formData.append("requestId", id);
            formData.append(
                "documentName",
                existingCount > 0 ? `${reqDocName} ${existingCount + 1}` : reqDocName
            );
            formData.append("documentType", reqDocName);

            await axios.post(`${API_URL}/documents/upload`, formData, {
                headers: {
                    Authorization: `Bearer ${token}`,
                    "Content-Type": "multipart/form-data"
                }
            });

            await reloadCustomerDocuments();
            setUploadActionSuccess(`Uploaded "${reqDocName}" successfully.`);
        } catch (err) {
            console.error("Failed to upload document:", err);
            setUploadActionError(
                err.response?.data?.message ||
                (typeof err.response?.data === "string" ? err.response.data : null) ||
                "Failed to upload document."
            );
        } finally {
            setUploadingDocKey(null);
        }
    };

    const handleReplaceDocument = async (oldDoc, file) => {
        if (!file || !oldDoc) return;
        setUploadActionError("");
        setUploadActionSuccess("");

        const validationErr = validateUploadFile(file);
        if (validationErr) {
            setUploadActionError(validationErr);
            return;
        }

        try {
            setUploadingDocKey(`replace-${oldDoc.id}`);
            const token = localStorage.getItem("token");
            const formData = new FormData();
            formData.append("file", file);
            formData.append("requestId", id);
            formData.append("documentName", oldDoc.documentName || oldDoc.documentType || "Document");
            formData.append("documentType", oldDoc.documentType || oldDoc.documentName || "Document");

            await axios.post(`${API_URL}/documents/upload`, formData, {
                headers: {
                    Authorization: `Bearer ${token}`,
                    "Content-Type": "multipart/form-data"
                }
            });

            await axios.delete(`${API_URL}/documents/${oldDoc.id}`, {
                headers: {
                    Authorization: `Bearer ${token}`
                }
            });

            await reloadCustomerDocuments();
            setUploadActionSuccess(`Replaced "${oldDoc.documentName}" successfully.`);
        } catch (err) {
            console.error("Failed to replace document:", err);
            setUploadActionError(
                err.response?.data?.message ||
                (typeof err.response?.data === "string" ? err.response.data : null) ||
                "Failed to replace document."
            );
        } finally {
            setUploadingDocKey(null);
        }
    };

    const handleDeleteClick = (doc) => {
        setDeleteError("");
        setDocumentToDelete(doc);
    };

    const handleConfirmDelete = async () => {
        if (!documentToDelete) return;
        try {
            setIsDeleting(true);
            setDeleteError("");
            const token = localStorage.getItem("token");
            await axios.delete(`${API_URL}/documents/${documentToDelete.id}`, {
                headers: {
                    Authorization: `Bearer ${token}`
                }
            });
            await reloadCustomerDocuments();
            setDocumentToDelete(null);
        } catch (err) {
            console.error("Failed to delete document:", err);
            setDeleteError(
                err.response?.data?.message ||
                (typeof err.response?.data === "string" ? err.response?.data : null) ||
                "Failed to delete document. Please try again."
            );
        } finally {
            setIsDeleting(false);
        }
    };

    const handleCancelDelete = () => {
        if (!isDeleting) {
            setDocumentToDelete(null);
            setDeleteError("");
        }
    };

    if (loading) {
        return <LoadingScreen message="Loading request details..." />;
    }

    if (!request) {
        return (
            <div className="page-bg">
                <div className="request-details-page">
                    <div className="request-details-container">
                        <div className="glass-card">
                            <h2>Request Not Found</h2>
                            <p>
                                The requested application could not be found.
                            </p>
                        </div>
                    </div>
                </div>
            </div>
        );
    }

    return (

        <div className="page-bg">

            <div className="request-details-page">

                <div className="request-details-container">

                    {/* Header */}

                    <div className="request-header">

                        <div>

                            <p className="request-id">

                                Request #{request.id}

                            </p>

                            <h1 className="request-title">

                                {request.service?.serviceName}

                            </h1>

                            {request.service?.description && (
                                <p className="request-service-description">
                                    {request.service.description}
                                </p>
                            )}

                            {(userRole === "EMPLOYEE" || userRole === "OWNER") && employeeRequestMeta && (
                                <div className="request-assignment-meta">
                                    {employeeRequestMeta.assignedEmployeeName ? (
                                        <span
                                            className={`assignment-indicator ${
                                                isAssignedToLoggedInEmployee
                                                    ? "indicator-self"
                                                    : "indicator-other"
                                            }`}
                                        >
                                            {isAssignedToLoggedInEmployee
                                                ? `Assigned to You (${employeeRequestMeta.assignedEmployeeName})`
                                                : `Assigned to ${employeeRequestMeta.assignedEmployeeName}`}
                                        </span>
                                    ) : (
                                        <span className="assignment-indicator indicator-unassigned">
                                            Unassigned
                                        </span>
                                    )}
                                    {employeeRequestMeta.taskStatus && (
                                        <span className="task-status-indicator">
                                            Task: {employeeRequestMeta.taskStatus.replaceAll("_", " ")}
                                        </span>
                                    )}
                                </div>
                            )}

                        </div>

                        <span
                            className={`request-status ${
                                request.status === "PENDING"
                                    ? "status-pending"
                                    : request.status === "ASSIGNED"
                                        ? "status-assigned"
                                        : request.status === "IN_PROGRESS"
                                            ? "status-progress"
                                            : "status-completed"
                            }`}
                        >

                        {request.status?.replace("_", " ")}

                    </span>

                    </div>

                    {/* Main Layout */}

                    <div className="request-layout">

                        {/* Left Section */}

                        <div className="request-left-column">

                            <div className="glass-card">
                                {/* Applicant */}

                                <h3 className="section-title">
                                    Applicant
                                </h3>

                                <div className="applicant-grid">

                                    <div className="info-card">

                                        <p className="info-label">
                                            Customer
                                        </p>

                                        <p className="info-value">
                                            {request.customerName}
                                        </p>

                                    </div>

                                    <div className="info-card">

                                        <p className="info-label">
                                            Phone
                                        </p>

                                        <p className="info-value">
                                            {request.phoneNumber}
                                        </p>

                                    </div>

                                </div>

                                <h4 className="subsection-title">
                                    Application Details
                                </h4>

                                <div className="details-list">

                                    {formResponses.map(response => (

                                        <div
                                            key={response.fieldName}
                                            className="detail-row"
                                        >

                <span className="detail-label">
                    {response.fieldName}
                </span>

                                            <span className="detail-value">
                    {response.value || "-"}
                </span>

                                        </div>

                                    ))}

                                </div>

                            </div>

                            <div className="glass-card">

                                <div className="documents-section-header">
                                    <h3 className="section-title">
                                        Documents &amp; Requirements
                                    </h3>
                                    {documentChecklist.length > 0 && (
                                        <div className="documents-summary-pills">
                                            <span className="summary-pill pill-uploaded">
                                                Uploaded: {customerDocuments.length}
                                            </span>
                                            {pendingMandatoryCount > 0 ? (
                                                <span className="summary-pill pill-pending">
                                                    Missing Mandatory: {pendingMandatoryCount}
                                                </span>
                                            ) : (
                                                <span className="summary-pill pill-complete">
                                                    All Mandatory Uploaded
                                                </span>
                                            )}
                                        </div>
                                    )}
                                </div>

                                {uploadActionError && (
                                    <div className="doc-action-banner banner-error">
                                        ⚠️ {uploadActionError}
                                    </div>
                                )}

                                {uploadActionSuccess && (
                                    <div className="doc-action-banner banner-success">
                                        ✅ {uploadActionSuccess}
                                    </div>
                                )}

                                {documentChecklist.length > 0 && (
                                    <div className="checklist-list">
                                        {documentChecklist.map(({ reqDoc, isMandatory, uploads, status }) => (
                                            <div
                                                key={reqDoc.id}
                                                className={`checklist-item checklist-${status.toLowerCase()}`}
                                            >
                                                <div className="checklist-item-top">
                                                    <div className="checklist-title-group">
                                                        <span className="checklist-doc-name">
                                                            {reqDoc.documentName}
                                                        </span>
                                                        <span className={`req-kind-badge ${isMandatory ? "kind-mandatory" : "kind-optional"}`}>
                                                            {isMandatory ? "Mandatory" : "Optional"}
                                                        </span>
                                                    </div>

                                                    <div className="checklist-status-group">
                                                        {status === "UPLOADED" && (
                                                            <span className="doc-state-badge state-uploaded">
                                                                Uploaded ({uploads.length})
                                                            </span>
                                                        )}
                                                        {status === "MISSING_PENDING" && (
                                                            <span className="doc-state-badge state-missing">
                                                                Missing / Pending
                                                            </span>
                                                        )}
                                                        {status === "OPTIONAL_SKIPPED" && (
                                                            <span className="doc-state-badge state-optional-skipped">
                                                                Optional — Not uploaded
                                                            </span>
                                                        )}

                                                        {canCustomerUploadLater && (
                                                            <label className="late-upload-btn">
                                                                {uploadingDocKey === `late-${reqDoc.documentName}`
                                                                    ? "Uploading..."
                                                                    : uploads.length > 0
                                                                        ? "+ Add File"
                                                                        : "Upload"}
                                                                <input
                                                                    type="file"
                                                                    accept=".pdf,.jpg,.jpeg,.png,.heic,.heif"
                                                                    hidden
                                                                    disabled={uploadingDocKey !== null}
                                                                    onChange={(e) => {
                                                                        const file = e.target.files?.[0];
                                                                        if (file) {
                                                                            handleLateUpload(reqDoc.documentName, file, uploads.length);
                                                                        }
                                                                        e.target.value = "";
                                                                    }}
                                                                />
                                                            </label>
                                                        )}
                                                    </div>
                                                </div>

                                                {uploads.length > 0 && (
                                                    <div className="checklist-uploads-grid">
                                                        {uploads.map(doc => (
                                                            <div key={doc.id} className="document-card">
                                                                <div
                                                                    className="document-info clickable"
                                                                    onClick={() => downloadDocument(doc.id, doc.fileName)}
                                                                    title={`Download ${doc.documentName}`}
                                                                    role="button"
                                                                    tabIndex={0}
                                                                    onKeyDown={(e) => {
                                                                        if (e.key === "Enter" || e.key === " ") {
                                                                            downloadDocument(doc.id, doc.fileName);
                                                                        }
                                                                    }}
                                                                >
                                                                    <span className="document-icon">📄</span>
                                                                    <div className="document-text-group">
                                                                        <span className="document-name" title={doc.documentName}>
                                                                            {doc.documentName}
                                                                        </span>
                                                                        {doc.fileName && doc.fileName !== doc.documentName && (
                                                                            <span className="document-filename" title={doc.fileName}>
                                                                                {doc.fileName}
                                                                            </span>
                                                                        )}
                                                                        <div className="document-meta-tags">
                                                                            {doc.uploadedAt && (
                                                                                <span className="doc-timestamp">
                                                                                    {new Date(doc.uploadedAt).toLocaleString("en-IN", {
                                                                                        day: "2-digit",
                                                                                        month: "short",
                                                                                        hour: "numeric",
                                                                                        minute: "2-digit",
                                                                                        hour12: true
                                                                                    })}
                                                                                </span>
                                                                            )}
                                                                            {isUploadedLater(doc) && (
                                                                                <span className="uploaded-later-tag">
                                                                                    Uploaded later
                                                                                </span>
                                                                            )}
                                                                        </div>
                                                                    </div>
                                                                </div>

                                                                <div className="document-actions">
                                                                    {canCustomerUploadLater && (
                                                                        <label
                                                                            className="replace-doc-btn"
                                                                            title="Replace document"
                                                                        >
                                                                            {uploadingDocKey === `replace-${doc.id}` ? "..." : "↻"}
                                                                            <input
                                                                                type="file"
                                                                                accept=".pdf,.jpg,.jpeg,.png,.heic,.heif"
                                                                                hidden
                                                                                disabled={uploadingDocKey !== null}
                                                                                onChange={(e) => {
                                                                                    const file = e.target.files?.[0];
                                                                                    if (file) {
                                                                                        handleReplaceDocument(doc, file);
                                                                                    }
                                                                                    e.target.value = "";
                                                                                }}
                                                                            />
                                                                        </label>
                                                                    )}

                                                                    <button
                                                                        type="button"
                                                                        onClick={() => previewDocument(doc.id, doc.fileName, doc.documentName)}
                                                                        className="preview-icon"
                                                                        title="Preview document"
                                                                        aria-label={`Preview ${doc.documentName}`}
                                                                    >
                                                                        👁
                                                                    </button>

                                                                    <button
                                                                        type="button"
                                                                        onClick={() => downloadDocument(doc.id, doc.fileName)}
                                                                        className="download-icon"
                                                                        title="Download document"
                                                                        aria-label={`Download ${doc.documentName}`}
                                                                    >
                                                                        ⬇
                                                                    </button>

                                                                    {canDeleteCustomerDocs && (
                                                                        <button
                                                                            type="button"
                                                                            onClick={(e) => {
                                                                                e.stopPropagation();
                                                                                handleDeleteClick(doc);
                                                                            }}
                                                                            className="delete-doc-btn"
                                                                            title="Delete document"
                                                                            aria-label={`Delete ${doc.documentName}`}
                                                                        >
                                                                            🗑️
                                                                        </button>
                                                                    )}
                                                                </div>
                                                            </div>
                                                        ))}
                                                    </div>
                                                )}
                                            </div>
                                        ))}
                                    </div>
                                )}

                                {extraOrHistoricalDocuments.length > 0 && (
                                    <>
                                        {documentChecklist.length > 0 && (
                                            <h4 className="subsection-title">
                                                Additional / Historical Uploaded Documents
                                            </h4>
                                        )}
                                        <div className="documents-grid">
                                            {extraOrHistoricalDocuments.map(doc => (
                                                <div
                                                    key={doc.id}
                                                    className="document-card"
                                                >
                                                    <div
                                                        className="document-info clickable"
                                                        onClick={() =>
                                                            downloadDocument(
                                                                doc.id,
                                                                doc.fileName
                                                            )
                                                        }
                                                        title={`Download ${doc.documentName}`}
                                                        role="button"
                                                        tabIndex={0}
                                                        onKeyDown={(e) => {
                                                            if (e.key === "Enter" || e.key === " ") {
                                                                downloadDocument(doc.id, doc.fileName);
                                                            }
                                                        }}
                                                    >
                                                        <span className="document-icon">
                                                            📄
                                                        </span>

                                                        <div className="document-text-group">
                                                            <span className="document-name" title={doc.documentName}>
                                                                {doc.documentName}
                                                            </span>
                                                            {doc.fileName && doc.fileName !== doc.documentName && (
                                                                <span className="document-filename" title={doc.fileName}>
                                                                    {doc.fileName}
                                                                </span>
                                                            )}
                                                            {isUploadedLater(doc) && (
                                                                <span className="uploaded-later-tag">
                                                                    Uploaded later
                                                                </span>
                                                            )}
                                                        </div>
                                                    </div>

                                                    <div className="document-actions">
                                                        {canCustomerUploadLater && (
                                                            <label
                                                                className="replace-doc-btn"
                                                                title="Replace document"
                                                            >
                                                                {uploadingDocKey === `replace-${doc.id}` ? "..." : "↻"}
                                                                <input
                                                                    type="file"
                                                                    accept=".pdf,.jpg,.jpeg,.png,.heic,.heif"
                                                                    hidden
                                                                    disabled={uploadingDocKey !== null}
                                                                    onChange={(e) => {
                                                                        const file = e.target.files?.[0];
                                                                        if (file) {
                                                                            handleReplaceDocument(doc, file);
                                                                        }
                                                                        e.target.value = "";
                                                                    }}
                                                                />
                                                            </label>
                                                        )}

                                                        <button
                                                            type="button"
                                                            onClick={() =>
                                                                previewDocument(
                                                                    doc.id,
                                                                    doc.fileName,
                                                                    doc.documentName
                                                                )
                                                            }
                                                            className="preview-icon"
                                                            title="Preview document"
                                                            aria-label={`Preview ${doc.documentName}`}
                                                        >
                                                            👁
                                                        </button>

                                                        <button
                                                            type="button"
                                                            onClick={() =>
                                                                downloadDocument(
                                                                    doc.id,
                                                                    doc.fileName
                                                                )
                                                            }
                                                            className="download-icon"
                                                            title="Download document"
                                                            aria-label={`Download ${doc.documentName}`}
                                                        >
                                                            ⬇
                                                        </button>

                                                        {canDeleteCustomerDocs && (
                                                            <button
                                                                type="button"
                                                                onClick={(e) => {
                                                                    e.stopPropagation();
                                                                    handleDeleteClick(doc);
                                                                }}
                                                                className="delete-doc-btn"
                                                                title="Delete document"
                                                                aria-label={`Delete ${doc.documentName}`}
                                                            >
                                                                🗑️
                                                            </button>
                                                        )}
                                                    </div>
                                                </div>
                                            ))}
                                        </div>
                                    </>
                                )}

                                {documentChecklist.length === 0 && customerDocuments.length === 0 && (
                                    <p className="no-documents-message">No uploaded documents available.</p>
                                )}

                            </div>

                            {/* Result Documents */}

                            {

                                resultDocuments.length > 0 && (

                                    <div className="glass-card">

                                        <h3 className="section-title">

                                            Result Documents

                                        </h3>

                                        <div className="documents-grid">

                                            {

                                                resultDocuments.map(doc => (

                                                    <div
                                                        key={doc.id}
                                                        className="result-document-card"
                                                    >
                                                        <div
                                                            className="document-info clickable"
                                                            onClick={() =>
                                                                downloadDocument(
                                                                    doc.id,
                                                                    doc.fileName
                                                                )
                                                            }
                                                            role="button"
                                                            tabIndex={0}
                                                            onKeyDown={(e) => {
                                                                if (e.key === "Enter" || e.key === " ") {
                                                                    downloadDocument(doc.id, doc.fileName);
                                                                }
                                                            }}
                                                        >
                                                            <span className="document-icon">
                                                                📜
                                                            </span>

                                                            <span className="document-name">
                                                                {doc.documentName}
                                                            </span>
                                                        </div>

                                                        <div className="document-actions">
                                                            <button
                                                                type="button"
                                                                onClick={() =>
                                                                    previewDocument(
                                                                        doc.id,
                                                                        doc.fileName,
                                                                        doc.documentName
                                                                    )
                                                                }
                                                                className="preview-icon"
                                                                title="Preview result document"
                                                                aria-label={`Preview ${doc.documentName}`}
                                                            >
                                                                👁
                                                            </button>
                                                            <button
                                                                type="button"
                                                                onClick={() =>
                                                                    downloadDocument(
                                                                        doc.id,
                                                                        doc.fileName
                                                                    )
                                                                }
                                                                className="download-icon"
                                                                title="Download result document"
                                                                aria-label={`Download ${doc.documentName}`}
                                                            >
                                                                ⬇
                                                            </button>
                                                        </div>
                                                    </div>
                                                ))

                                            }

                                        </div>

                                    </div>

                                )

                            }

                        </div>

                        {/* Timeline */}

                        <div className="timeline-card">

                            <h3 className="section-title">

                                Status Timeline

                            </h3>

                            <div className="timeline-list">

                                <div className="timeline-item">

                                    <div className="timeline-dot submitted-dot"></div>

                                    <div>

                                        <p className="timeline-title">

                                            Submitted

                                        </p>

                                        <p className="timeline-text">

                                            Request Created

                                        </p>

                                    </div>

                                </div>

                                <div className="timeline-item">

                                    <div className="timeline-dot assigned-dot"></div>

                                    <div>

                                        <p className="timeline-title">

                                            Assigned

                                        </p>

                                        <p className="timeline-text">

                                            Employee Assigned

                                        </p>

                                    </div>

                                </div>

                                <div className="timeline-item">

                                    <div className="timeline-dot progress-dot"></div>

                                    <div>

                                        <p className="timeline-title">

                                            In Progress

                                        </p>

                                        <p className="timeline-text">

                                            Processing Request

                                        </p>

                                    </div>

                                </div>

                                <div className="timeline-item">

                                    <div className="timeline-dot completed-dot"></div>

                                    <div>

                                        <p className="timeline-title">

                                            Completed

                                        </p>

                                        <p className="timeline-text">

                                            Final Status

                                        </p>

                                    </div>

                                </div>

                            </div>

                        </div>

                    </div>

                </div>

            </div>

            <DeleteConfirmationModal
                isOpen={Boolean(documentToDelete)}
                documentName={documentToDelete?.documentName || documentToDelete?.fileName}
                isDeleting={isDeleting}
                errorMessage={deleteError}
                onConfirm={handleConfirmDelete}
                onCancel={handleCancelDelete}
            />

            {previewDoc && (
                <div className="doc-preview-overlay" onClick={closePreview}>
                    <div className="doc-preview-modal" onClick={(e) => e.stopPropagation()}>
                        <div className="doc-preview-header">
                            <h3 className="doc-preview-title">{previewDoc.title}</h3>
                            <div className="doc-preview-controls">
                                <button
                                    type="button"
                                    className="download-icon"
                                    onClick={() => downloadDocument(previewDoc.id, previewDoc.fileName)}
                                    title="Download document"
                                >
                                    ⬇
                                </button>
                                <button
                                    type="button"
                                    className="doc-preview-close"
                                    onClick={closePreview}
                                    aria-label="Close preview"
                                >
                                    ✕
                                </button>
                            </div>
                        </div>
                        <div className="doc-preview-body">
                            {previewDoc.contentType.startsWith("image/") ? (
                                <img
                                    src={previewDoc.url}
                                    alt={previewDoc.title}
                                    className="doc-preview-image"
                                />
                            ) : previewDoc.contentType === "application/pdf" ? (
                                <iframe
                                    src={previewDoc.url}
                                    title={previewDoc.title}
                                    className="doc-preview-frame"
                                />
                            ) : (
                                <p className="no-documents-message">
                                    Preview not available for this file type. Use the download button above.
                                </p>
                            )}
                        </div>
                    </div>
                </div>
            )}

        </div>

    );

}

export default RequestDetails;
