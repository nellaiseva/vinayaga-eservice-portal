import { useEffect, useState } from "react";
import { useParams, useNavigate, Link } from "react-router-dom";
import axios from "axios";
import DashboardLayout from "../../layouts/DashboardLayout";
import LoadingScreen from "../../components/LoadingScreen";
import { API_URL } from "../../config";
import "./EditService.css";

function EditService() {
    const { id } = useParams();
    const navigate = useNavigate();

    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [errorMessage, setErrorMessage] = useState("");
    const [successMessage, setSuccessMessage] = useState("");

    // Section A: Service Details
    const [serviceName, setServiceName] = useState("");
    const [description, setDescription] = useState("");
    const [active, setActive] = useState(true);
    const [categoryId, setCategoryId] = useState("");
    const [categories, setCategories] = useState([]);

    // Section B: Required Documents
    const [documents, setDocuments] = useState([]);
    const [editingDocKey, setEditingDocKey] = useState(null);
    const [editingDocName, setEditingDocName] = useState("");

    // Add Document form state
    const [showAddForm, setShowAddForm] = useState(false);
    const [newDocName, setNewDocName] = useState("");
    const [newDocMandatory, setNewDocMandatory] = useState(true);
    const [newDocActive, setNewDocActive] = useState(true);

    const getAuthHeaders = () => {
        const token = localStorage.getItem("token");
        return {
            headers: {
                Authorization: `Bearer ${token}`
            }
        };
    };

    const loadAllData = async () => {
        try {
            setLoading(true);
            setErrorMessage("");

            const authConfig = getAuthHeaders();
            const [serviceRes, categoryRes, allCategoriesRes, docsRes] = await Promise.all([
                axios.get(`${API_URL}/admin/services/${id}`, authConfig),
                axios.get(`${API_URL}/admin/services/${id}/category`, authConfig),
                axios.get(`${API_URL}/service-categories`, authConfig),
                axios.get(`${API_URL}/admin/services/${id}/documents`, authConfig)
            ]);

            const svc = serviceRes.data;
            setServiceName(svc.serviceName || "");
            setDescription(svc.description || "");
            setActive(svc.active !== false);
            setCategoryId(categoryRes.data?.categoryId ? String(categoryRes.data.categoryId) : "");
            setCategories(allCategoriesRes.data || []);

            const loadedDocs = (docsRes.data || []).map((doc, idx) => ({
                ...doc,
                key: `db-${doc.id}`,
                mandatory: doc.mandatory !== false,
                active: doc.active !== false,
                displayOrder: doc.displayOrder ?? idx,
                isNew: false,
                dirty: false
            }));
            setDocuments(loadedDocs);
        } catch (err) {
            console.error("Failed to load service data:", err);
            setErrorMessage(
                err.response?.data?.message ||
                "Failed to load service details. Please verify your permissions and try again."
            );
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        void loadAllData();
    }, [id]);

    const handleAddDocument = () => {
        const trimmed = newDocName.trim();
        if (!trimmed) {
            setErrorMessage("Please enter a document name.");
            return;
        }

        const duplicate = documents.some(
            d => d.documentName.trim().toLowerCase() === trimmed.toLowerCase()
        );
        if (duplicate) {
            setErrorMessage(`Document "${trimmed}" already exists for this service.`);
            return;
        }

        setErrorMessage("");
        setSuccessMessage("");

        const tempKey = `new-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
        setDocuments(prev => [
            ...prev,
            {
                id: null,
                key: tempKey,
                documentName: trimmed,
                mandatory: newDocMandatory,
                active: newDocActive,
                displayOrder: prev.length,
                isNew: true,
                dirty: true
            }
        ]);

        setNewDocName("");
        setNewDocMandatory(true);
        setNewDocActive(true);
        setShowAddForm(false);
    };

    const startEditDocName = (doc) => {
        setEditingDocKey(doc.key);
        setEditingDocName(doc.documentName);
        setErrorMessage("");
    };

    const saveEditDocName = (docKey) => {
        const trimmed = editingDocName.trim();
        if (!trimmed) {
            setErrorMessage("Document name cannot be empty.");
            return;
        }

        const duplicate = documents.some(
            d => d.key !== docKey && d.documentName.trim().toLowerCase() === trimmed.toLowerCase()
        );
        if (duplicate) {
            setErrorMessage(`Another document named "${trimmed}" already exists.`);
            return;
        }

        setErrorMessage("");
        setDocuments(prev =>
            prev.map(d =>
                d.key === docKey
                    ? { ...d, documentName: trimmed, dirty: true }
                    : d
            )
        );
        setEditingDocKey(null);
        setEditingDocName("");
    };

    const cancelEditDocName = () => {
        setEditingDocKey(null);
        setEditingDocName("");
    };

    const toggleMandatory = (docKey) => {
        setSuccessMessage("");
        setDocuments(prev =>
            prev.map(d =>
                d.key === docKey
                    ? { ...d, mandatory: !d.mandatory, dirty: true }
                    : d
            )
        );
    };

    const toggleActiveStatus = (docKey) => {
        setSuccessMessage("");
        setDocuments(prev =>
            prev.map(d =>
                d.key === docKey
                    ? { ...d, active: !d.active, dirty: true }
                    : d
            )
        );
    };

    const moveDocument = (index, direction) => {
        const targetIndex = index + direction;
        if (targetIndex < 0 || targetIndex >= documents.length) return;

        setSuccessMessage("");
        setDocuments(prev => {
            const copy = [...prev];
            const [moved] = copy.splice(index, 1);
            copy.splice(targetIndex, 0, moved);
            return copy.map((d, idx) => ({
                ...d,
                displayOrder: idx
            }));
        });
    };

    const handleDeleteDocument = async (doc) => {
        setErrorMessage("");
        setSuccessMessage("");

        if (doc.isNew || !doc.id) {
            setDocuments(prev => prev.filter(d => d.key !== doc.key));
            return;
        }

        const confirmed = window.confirm(
            `Remove "${doc.documentName}"?\n\nIf existing customer requests reference this service/document, it will be safely disabled instead of permanently deleted so historical uploads remain intact.`
        );
        if (!confirmed) return;

        try {
            const res = await axios.delete(
                `${API_URL}/admin/services/${id}/documents/${doc.id}`,
                getAuthHeaders()
            );

            if (res.data?.disabled) {
                setDocuments(prev =>
                    prev.map(d =>
                        d.id === doc.id
                            ? { ...d, active: false, dirty: false }
                            : d
                    )
                );
                setSuccessMessage(
                    res.data.message || `"${doc.documentName}" was disabled to preserve historical requests.`
                );
            } else {
                setDocuments(prev => prev.filter(d => d.id !== doc.id));
                setSuccessMessage(res.data?.message || `"${doc.documentName}" deleted.`);
            }
        } catch (err) {
            console.error("Failed to delete document:", err);
            setErrorMessage(
                err.response?.data?.message || "Failed to delete document configuration."
            );
        }
    };

    const handleSaveChanges = async (e) => {
        e.preventDefault();
        if (saving) return;

        setErrorMessage("");
        setSuccessMessage("");

        const trimmedServiceName = serviceName.trim();
        if (!trimmedServiceName) {
            setErrorMessage("Service Name is required.");
            return;
        }

        // If user left an inline edit open, commit or block empty
        if (editingDocKey !== null) {
            const trimmedEdit = editingDocName.trim();
            if (!trimmedEdit) {
                setErrorMessage("Document name cannot be empty.");
                return;
            }
        }

        // Validate document names for blanks/duplicates
        const seenNames = new Set();
        for (const doc of documents) {
            const nameToCheck = (doc.key === editingDocKey ? editingDocName : doc.documentName).trim();
            if (!nameToCheck) {
                setErrorMessage("Document name cannot be empty.");
                return;
            }
            const lower = nameToCheck.toLowerCase();
            if (seenNames.has(lower)) {
                setErrorMessage(`Duplicate document name: "${nameToCheck}".`);
                return;
            }
            seenNames.add(lower);
        }

        setSaving(true);
        const authConfig = getAuthHeaders();

        try {
            // 1. Update Service Details
            await axios.put(
                `${API_URL}/admin/services/${id}`,
                {
                    serviceName: trimmedServiceName,
                    description: description.trim(),
                    active
                },
                authConfig
            );

            // 2. Update Category assignment safely
            await axios.put(
                `${API_URL}/admin/services/${id}/category`,
                {
                    categoryId: categoryId ? Number(categoryId) : null
                },
                authConfig
            );

            // 3. Persist new and edited documents while preserving exact order
            const finalOrderedIds = [];
            for (let idx = 0; idx < documents.length; idx++) {
                const rawDoc = documents[idx];
                const resolvedName = (
                    rawDoc.key === editingDocKey ? editingDocName : rawDoc.documentName
                ).trim();

                if (rawDoc.isNew) {
                    const createdRes = await axios.post(
                        `${API_URL}/admin/services/${id}/documents`,
                        {
                            documentName: resolvedName,
                            mandatory: rawDoc.mandatory,
                            active: rawDoc.active,
                            displayOrder: idx
                        },
                        authConfig
                    );
                    finalOrderedIds.push(createdRes.data.id);
                } else {
                    if (rawDoc.dirty || rawDoc.key === editingDocKey || rawDoc.displayOrder !== idx) {
                        await axios.put(
                            `${API_URL}/admin/services/${id}/documents/${rawDoc.id}`,
                            {
                                documentName: resolvedName,
                                mandatory: rawDoc.mandatory,
                                active: rawDoc.active,
                                displayOrder: idx
                            },
                            authConfig
                        );
                    }
                    finalOrderedIds.push(rawDoc.id);
                }
            }

            // 4. Persist final ordering explicitly
            if (finalOrderedIds.length > 0) {
                await axios.put(
                    `${API_URL}/admin/services/${id}/documents/reorder`,
                    finalOrderedIds,
                    authConfig
                );
            }

            setEditingDocKey(null);
            setEditingDocName("");
            await loadAllData();
            setSuccessMessage("Service details and document configuration saved successfully.");
        } catch (err) {
            console.error("Failed to save changes:", err);
            setErrorMessage(
                err.response?.data?.message ||
                (typeof err.response?.data === "string" ? err.response.data : null) ||
                "Failed to save changes. Please try again."
            );
        } finally {
            setSaving(false);
        }
    };

    if (loading) {
        return <LoadingScreen message="Loading service configuration..." />;
    }

    return (
        <DashboardLayout>
            <div className="page-bg">
                <div className="edit-service-page">
                    <div className="edit-service-container">
                        <div className="edit-service-topbar">
                            <div>
                                <Link to="/services" className="back-services-link">
                                    ← Back to Services
                                </Link>
                                <h1 className="edit-service-title">Edit Service</h1>
                                <p className="edit-service-subtitle">
                                    Manage service details, category, status, and required document rules.
                                </p>
                            </div>
                        </div>

                        {errorMessage && (
                            <div className="edit-alert edit-alert-error" role="alert">
                                ⚠️ {errorMessage}
                            </div>
                        )}

                        {successMessage && (
                            <div className="edit-alert edit-alert-success" role="status">
                                ✅ {successMessage}
                            </div>
                        )}

                        <form onSubmit={handleSaveChanges} className="edit-service-sections">
                            {/* Section A: Service Details */}
                            <section className="edit-section-card">
                                <div className="edit-section-header">
                                    <div>
                                        <h2 className="edit-section-title">Service Details</h2>
                                        <p className="edit-section-desc">
                                            Basic service information shown to customers.
                                        </p>
                                    </div>
                                    <span className={`service-status-pill ${active ? "pill-active" : "pill-inactive"}`}>
                                        {active ? "● Active" : "● Inactive"}
                                    </span>
                                </div>

                                <div className="edit-details-grid">
                                    <div className="form-group">
                                        <label className="form-label" htmlFor="service-name-input">
                                            Service Name
                                        </label>
                                        <input
                                            id="service-name-input"
                                            className="form-input"
                                            value={serviceName}
                                            onChange={(e) => setServiceName(e.target.value)}
                                            placeholder="e.g. Community Certificate"
                                            required
                                        />
                                    </div>

                                    <div className="form-group">
                                        <label className="form-label" htmlFor="service-category-select">
                                            Category
                                        </label>
                                        <select
                                            id="service-category-select"
                                            className="form-select"
                                            value={categoryId}
                                            onChange={(e) => setCategoryId(e.target.value)}
                                        >
                                            <option value="">Uncategorized</option>
                                            {categories.map((cat) => (
                                                <option key={cat.id} value={String(cat.id)}>
                                                    {cat.name}{cat.active === false ? " (Inactive)" : ""}
                                                </option>
                                            ))}
                                        </select>
                                    </div>

                                    <div className="form-group form-group-full">
                                        <label className="form-label" htmlFor="service-description-input">
                                            Description
                                        </label>
                                        <textarea
                                            id="service-description-input"
                                            className="form-textarea"
                                            value={description}
                                            onChange={(e) => setDescription(e.target.value)}
                                            placeholder="Briefly describe this service"
                                        />
                                    </div>

                                    <div className="form-group">
                                        <label className="form-label" htmlFor="service-status-select">
                                            Service Status
                                        </label>
                                        <select
                                            id="service-status-select"
                                            className="form-select"
                                            value={active ? "ACTIVE" : "INACTIVE"}
                                            onChange={(e) => setActive(e.target.value === "ACTIVE")}
                                        >
                                            <option value="ACTIVE">Active (Visible to customers)</option>
                                            <option value="INACTIVE">Inactive (Hidden from new requests)</option>
                                        </select>
                                    </div>
                                </div>
                            </section>

                            {/* Section B: Required Documents */}
                            <section className="edit-section-card">
                                <div className="edit-section-header">
                                    <div>
                                        <h2 className="edit-section-title">Required Documents</h2>
                                        <p className="edit-section-desc">
                                            Configure document requirements, optionality, visibility, and display order.
                                        </p>
                                    </div>
                                    <button
                                        type="button"
                                        className="add-doc-trigger-btn"
                                        onClick={() => {
                                            setShowAddForm(prev => !prev);
                                            setErrorMessage("");
                                        }}
                                    >
                                        {showAddForm ? "Cancel" : "+ Add Document"}
                                    </button>
                                </div>

                                {showAddForm && (
                                    <div className="add-doc-panel">
                                        <div className="add-doc-fields">
                                            <input
                                                type="text"
                                                className="form-input"
                                                placeholder="Document Name (e.g. Income Certificate)"
                                                value={newDocName}
                                                onChange={(e) => setNewDocName(e.target.value)}
                                            />
                                            <select
                                                className="form-select"
                                                value={newDocMandatory ? "MANDATORY" : "OPTIONAL"}
                                                onChange={(e) => setNewDocMandatory(e.target.value === "MANDATORY")}
                                            >
                                                <option value="MANDATORY">Mandatory</option>
                                                <option value="OPTIONAL">Optional</option>
                                            </select>
                                            <select
                                                className="form-select"
                                                value={newDocActive ? "ACTIVE" : "DISABLED"}
                                                onChange={(e) => setNewDocActive(e.target.value === "ACTIVE")}
                                            >
                                                <option value="ACTIVE">Active</option>
                                                <option value="DISABLED">Disabled</option>
                                            </select>
                                            <button
                                                type="button"
                                                className="add-doc-confirm-btn"
                                                onClick={handleAddDocument}
                                            >
                                                Add
                                            </button>
                                        </div>
                                    </div>
                                )}

                                {documents.length === 0 ? (
                                    <div className="empty-docs-state">
                                        No documents configured for this service yet. Click &ldquo;+ Add Document&rdquo; to add one.
                                    </div>
                                ) : (
                                    <div className="docs-control-table-wrapper">
                                        <table className="docs-control-table">
                                            <thead>
                                                <tr>
                                                    <th>Order</th>
                                                    <th>Document Name</th>
                                                    <th>Requirement</th>
                                                    <th>Status</th>
                                                    <th className="text-right">Actions</th>
                                                </tr>
                                            </thead>
                                            <tbody>
                                                {documents.map((doc, index) => (
                                                    <tr
                                                        key={doc.key}
                                                        className={!doc.active ? "doc-row-disabled" : ""}
                                                    >
                                                        <td className="doc-order-cell">
                                                            <div className="reorder-controls">
                                                                <span className="order-number">{index + 1}</span>
                                                                <button
                                                                    type="button"
                                                                    className="reorder-btn"
                                                                    disabled={index === 0}
                                                                    onClick={() => moveDocument(index, -1)}
                                                                    title="Move up"
                                                                    aria-label={`Move ${doc.documentName} up`}
                                                                >
                                                                    ↑
                                                                </button>
                                                                <button
                                                                    type="button"
                                                                    className="reorder-btn"
                                                                    disabled={index === documents.length - 1}
                                                                    onClick={() => moveDocument(index, 1)}
                                                                    title="Move down"
                                                                    aria-label={`Move ${doc.documentName} down`}
                                                                >
                                                                    ↓
                                                                </button>
                                                            </div>
                                                        </td>

                                                        <td className="doc-name-cell">
                                                            {editingDocKey === doc.key ? (
                                                                <div className="inline-edit-group">
                                                                    <input
                                                                        type="text"
                                                                        className="inline-edit-input"
                                                                        value={editingDocName}
                                                                        onChange={(e) => setEditingDocName(e.target.value)}
                                                                        onKeyDown={(e) => {
                                                                            if (e.key === "Enter") {
                                                                                e.preventDefault();
                                                                                saveEditDocName(doc.key);
                                                                            } else if (e.key === "Escape") {
                                                                                cancelEditDocName();
                                                                            }
                                                                        }}
                                                                        autoFocus
                                                                    />
                                                                    <button
                                                                        type="button"
                                                                        className="inline-save-btn"
                                                                        onClick={() => saveEditDocName(doc.key)}
                                                                    >
                                                                        Done
                                                                    </button>
                                                                    <button
                                                                        type="button"
                                                                        className="inline-cancel-btn"
                                                                        onClick={cancelEditDocName}
                                                                    >
                                                                        Cancel
                                                                    </button>
                                                                </div>
                                                            ) : (
                                                                <div className="doc-name-display">
                                                                    <span>{doc.documentName}</span>
                                                                    {doc.isNew && (
                                                                        <span className="unsaved-tag">New</span>
                                                                    )}
                                                                </div>
                                                            )}
                                                        </td>

                                                        <td>
                                                            <button
                                                                type="button"
                                                                className={`toggle-badge ${doc.mandatory ? "badge-mandatory" : "badge-optional"}`}
                                                                onClick={() => toggleMandatory(doc.key)}
                                                                title="Click to switch between Mandatory and Optional"
                                                            >
                                                                {doc.mandatory ? "Mandatory" : "Optional"}
                                                            </button>
                                                        </td>

                                                        <td>
                                                            <button
                                                                type="button"
                                                                className={`toggle-badge ${doc.active ? "badge-active" : "badge-disabled"}`}
                                                                onClick={() => toggleActiveStatus(doc.key)}
                                                                title="Click to enable or disable this document"
                                                            >
                                                                {doc.active ? "Active" : "Disabled"}
                                                            </button>
                                                        </td>

                                                        <td className="doc-actions-cell">
                                                            <div className="doc-row-actions">
                                                                <button
                                                                    type="button"
                                                                    className="row-action-btn row-edit-btn"
                                                                    onClick={() => startEditDocName(doc)}
                                                                >
                                                                    Edit
                                                                </button>
                                                                <button
                                                                    type="button"
                                                                    className="row-action-btn row-delete-btn"
                                                                    onClick={() => handleDeleteDocument(doc)}
                                                                >
                                                                    Delete
                                                                </button>
                                                            </div>
                                                        </td>
                                                    </tr>
                                                ))}
                                            </tbody>
                                        </table>
                                    </div>
                                )}

                                <p className="docs-legend-note">
                                    Note: Mandatory documents can still be skipped at initial submission and uploaded later.
                                    Disabled documents are hidden from new applications while preserving historical uploaded files.
                                </p>
                            </section>

                            <div className="edit-footer-actions">
                                <button
                                    type="button"
                                    className="cancel-service-button"
                                    onClick={() => navigate("/services")}
                                    disabled={saving}
                                >
                                    Cancel
                                </button>
                                <button
                                    type="submit"
                                    className="update-service-button"
                                    disabled={saving}
                                >
                                    {saving ? "Saving Changes..." : "Save Changes"}
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            </div>
        </DashboardLayout>
    );
}

export default EditService;
