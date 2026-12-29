
import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import Header from "../components/layout/Header";
import {
  getEndpoints,
  createEndpoint,
  updateEndpoint,
  deleteEndpoint,
} from "../services/api";
import type { Endpoint } from "../types/endpoint";

const CHECK_INTERVAL_PRESETS = ["5", "10", "30"];
const MAX_CHECK_INTERVAL_MINUTES = 2147483647;

function getScheduleSelection(intervalMinutes: number): string {
  return CHECK_INTERVAL_PRESETS.includes(String(intervalMinutes))
    ? String(intervalMinutes)
    : "custom";
}

function getCheckIntervalMinutes(
  selection: string,
  customInterval: string
): number | null {
  const intervalMinutes = Number(
    selection === "custom" ? customInterval : selection
  );
  return Number.isInteger(intervalMinutes) &&
    intervalMinutes >= 1 &&
    intervalMinutes <= MAX_CHECK_INTERVAL_MINUTES
    ? intervalMinutes
    : null;
}

function CheckIntervalField({
  id,
  selection,
  customInterval,
  onSelectionChange,
  onCustomIntervalChange,
  disabled = false,
}: {
  id: string;
  selection: string;
  customInterval: string;
  onSelectionChange: (selection: string) => void;
  onCustomIntervalChange: (interval: string) => void;
  disabled?: boolean;
}) {
  return (
    <div className="form-group">
      <label htmlFor={`${id}-schedule`}>Health Check Schedule</label>
      <select
        id={`${id}-schedule`}
        value={selection}
        onChange={(event) => onSelectionChange(event.target.value)}
        disabled={disabled}
      >
        <option value="5">Every 5 minutes</option>
        <option value="10">Every 10 minutes</option>
        <option value="30">Every 30 minutes</option>
        <option value="custom">Custom</option>
      </select>

      {selection === "custom" && (
        <>
          <label htmlFor={`${id}-custom`}>Custom interval (minutes)</label>
          <input
            id={`${id}-custom`}
            type="number"
            min="1"
            max={MAX_CHECK_INTERVAL_MINUTES}
            step="1"
            value={customInterval}
            onChange={(event) => onCustomIntervalChange(event.target.value)}
            disabled={disabled}
            required
          />
        </>
      )}
    </div>
  );
}

function Endpoints() {
  const [endpoints, setEndpoints] = useState<Endpoint[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [showAddModal, setShowAddModal] = useState(false);
  const [name, setName] = useState("");
  const [url, setUrl] = useState("");
  const [scheduleSelection, setScheduleSelection] = useState("10");
  const [customInterval, setCustomInterval] = useState("15");
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [endpointToEdit, setEndpointToEdit] = useState<Endpoint | null>(null);
  const [editName, setEditName] = useState("");
  const [editUrl, setEditUrl] = useState("");
  const [editScheduleSelection, setEditScheduleSelection] = useState("10");
  const [editCustomInterval, setEditCustomInterval] = useState("15");
  const [editingId, setEditingId] = useState<number | null>(null);

  const [endpointToDelete, setEndpointToDelete] =
    useState<Endpoint | null>(null);
  const [deletingId, setDeletingId] = useState<number | null>(null);

  const [notification, setNotification] = useState<{
    type: "success" | "error";
    message: string;
  } | null>(null);

  const navigate = useNavigate();

  const loadEndpoints = useCallback(async () => {
    setLoading(true);
    setError(null);

    try {
      const data = await getEndpoints();
      setEndpoints(data);
    } catch (err) {
      console.error("Unable to load endpoints:", err);
      setError("Unable to load endpoints. Please try again.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadEndpoints();
  }, [loadEndpoints]);

  function openAddModal() {
    setName("");
    setUrl("");
    setScheduleSelection("10");
    setCustomInterval("15");
    setFormError(null);
    setShowAddModal(true);
  }

  function closeAddModal() {
    if (submitting) return;

    setShowAddModal(false);
    setName("");
    setUrl("");
    setScheduleSelection("10");
    setCustomInterval("15");
    setFormError(null);
  }

  async function handleSubmitEndpoint(
    event: React.FormEvent<HTMLFormElement>
  ) {
    event.preventDefault();
    setFormError(null);

    const trimmedName = name.trim();
    const trimmedUrl = url.trim();

    if (!trimmedName || !trimmedUrl) {
      setFormError("Please enter both endpoint name and URL.");
      return;
    }

    if (!/^https?:\/\/.+/i.test(trimmedUrl)) {
      setFormError("URL must start with http:// or https://.");
      return;
    }

    const intervalMinutes = getCheckIntervalMinutes(
      scheduleSelection,
      customInterval
    );
    if (intervalMinutes === null) {
      setFormError(
        "Custom health check interval must be between 1 and 2,147,483,647 whole minutes."
      );
      return;
    }

    setSubmitting(true);

    try {
      await createEndpoint({
        name: trimmedName,
        url: trimmedUrl,
        checkIntervalMinutes: intervalMinutes,
      });

      setShowAddModal(false);
      setName("");
      setUrl("");
      setScheduleSelection("10");
      setCustomInterval("15");

      await loadEndpoints();
    } catch (err) {
      console.error("Unable to create endpoint:", err);
      setFormError("Unable to create endpoint. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  function openEditModal(endpoint: Endpoint) {
    setEditName(endpoint.name);
    setEditUrl(endpoint.url);
    setEditScheduleSelection(
      getScheduleSelection(endpoint.checkIntervalMinutes)
    );
    setEditCustomInterval(String(endpoint.checkIntervalMinutes));
    setFormError(null);
    setEndpointToEdit(endpoint);
  }

  function closeEditModal() {
    if (editingId !== null) return;

    setEndpointToEdit(null);
    setEditName("");
    setEditUrl("");
    setEditScheduleSelection("10");
    setEditCustomInterval("15");
    setFormError(null);
  }

  async function handleUpdateEndpoint(
    event: React.FormEvent<HTMLFormElement>
  ) {
    event.preventDefault();
    setFormError(null);

    if (!endpointToEdit) return;

    const trimmedName = editName.trim();
    const trimmedUrl = editUrl.trim();

    if (!trimmedName || !trimmedUrl) {
      setFormError("Please enter both endpoint name and URL.");
      return;
    }

    if (!/^https?:\/\/.+/i.test(trimmedUrl)) {
      setFormError("URL must start with http:// or https://.");
      return;
    }

    const intervalMinutes = getCheckIntervalMinutes(
      editScheduleSelection,
      editCustomInterval
    );
    if (intervalMinutes === null) {
      setFormError(
        "Custom health check interval must be between 1 and 2,147,483,647 whole minutes."
      );
      return;
    }

    setEditingId(endpointToEdit.id);
    setNotification(null);

    try {
      await updateEndpoint(endpointToEdit.id, {
        name: trimmedName,
        url: trimmedUrl,
        checkIntervalMinutes: intervalMinutes,
      });

      setEndpointToEdit(null);
      setEditName("");
      setEditUrl("");
      setEditScheduleSelection("10");
      setEditCustomInterval("15");
      setNotification({
        type: "success",
        message: `Endpoint "${trimmedName}" has been updated successfully.`,
      });

      await loadEndpoints();
    } catch (err) {
      console.error("Unable to update endpoint:", err);
      setFormError("Unable to update endpoint. Please try again.");
    } finally {
      setEditingId(null);
    }
  }

  function openDeleteModal(endpoint: Endpoint) {
    setEndpointToDelete(endpoint);
  }

  function closeDeleteModal() {
    if (deletingId !== null) return;

    setEndpointToDelete(null);
  }

  async function confirmDeleteEndpoint() {
    if (!endpointToDelete || deletingId !== null) return;

    const endpoint = endpointToDelete;

    setDeletingId(endpoint.id);
    setNotification(null);

    try {
      await deleteEndpoint(endpoint.id);

      setEndpointToDelete(null);

      setNotification({
        type: "success",
        message: `Endpoint "${endpoint.name}" has been deleted successfully.`,
      });

      await loadEndpoints();
    } catch (err) {
      console.error("Unable to delete endpoint:", err);

      setEndpointToDelete(null);

      setNotification({
        type: "error",
        message: `Failed to delete "${endpoint.name}". Please try again.`,
      });
    } finally {
      setDeletingId(null);
    }
  }

  return (
    <main className="main-content">
      <Header />

      <section className="dashboard-content">
        <div className="welcome-section">
          <div>
            <h2>Endpoints</h2>
            <p>Manage your monitored services.</p>
          </div>

          <button
            className="add-endpoint-button"
            onClick={openAddModal}
          >
            + Add Endpoint
          </button>
        </div>

        {error && <p className="error-message">{error}</p>}

        {notification && (
          <div
            className={`toast-notification toast-${notification.type}`}
            role="alert"
          >
            <span className="toast-icon">
              {notification.type === "success" ? "✓" : "!"}
            </span>

            <span>{notification.message}</span>

            <button
              className="toast-close"
              onClick={() => setNotification(null)}
              aria-label="Close notification"
            >
              ×
            </button>
          </div>
        )}

        <section className="endpoint-section">
          <div className="section-heading">
            <h3>All Endpoints</h3>
            <span>{endpoints.length} endpoints</span>
          </div>

          <div className="table-container">
            <table className="endpoint-table">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>URL</th>
                  <th>Schedule</th>
                  <th>Actions</th>
                </tr>
              </thead>

              <tbody>
                {loading ? (
                  <tr>
                    <td colSpan={4}>Loading endpoints...</td>
                  </tr>
                ) : endpoints.length === 0 ? (
                  <tr>
                    <td colSpan={4}>No endpoints found.</td>
                  </tr>
                ) : (
                  endpoints.map((endpoint) => (
                    <tr key={endpoint.id}>
                      <td>{endpoint.name}</td>
                      <td>{endpoint.url}</td>
                      <td>Every {endpoint.checkIntervalMinutes} min</td>
                      <td>
                        <div className="endpoint-actions">
                          <button
                            className="endpoint-action-button"
                            onClick={() =>
                              navigate(`/endpoints/${endpoint.id}`)
                            }
                          >
                            View
                          </button>

                          <button
                            className="endpoint-action-button"
                            onClick={() => openEditModal(endpoint)}
                            disabled={editingId !== null || deletingId !== null}
                          >
                            Edit
                          </button>

                          <button
                            className="delete-endpoint-button"
                            onClick={() => openDeleteModal(endpoint)}
                            disabled={deletingId !== null || editingId !== null}
                            title="Delete endpoint"
                            aria-label={`Delete ${endpoint.name}`}
                          >
                            <svg
                              xmlns="http://www.w3.org/2000/svg"
                              width="17"
                              height="17"
                              viewBox="0 0 24 24"
                              fill="none"
                              stroke="currentColor"
                              strokeWidth="2"
                              strokeLinecap="round"
                              strokeLinejoin="round"
                            >
                              <path d="M3 6h18" />
                              <path d="M8 6V4h8v2" />
                              <path d="m19 6-1 14H6L5 6" />
                              <path d="M10 11v5" />
                              <path d="M14 11v5" />
                            </svg>
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </section>
      </section>

      {endpointToEdit && (
        <div
          className="modal-overlay"
          onClick={closeEditModal}
        >
          <div
            className="modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="edit-endpoint-title"
            onClick={(event) => event.stopPropagation()}
          >
            <div className="modal-header">
              <h3 id="edit-endpoint-title">Edit Endpoint</h3>

              <button
                className="modal-close"
                onClick={closeEditModal}
                disabled={editingId !== null}
                aria-label="Close edit form"
              >
                ×
              </button>
            </div>

            <form
              className="endpoint-form"
              onSubmit={handleUpdateEndpoint}
            >
              <div className="form-group">
                <label htmlFor="edit-endpoint-name">Endpoint Name</label>
                <input
                  id="edit-endpoint-name"
                  type="text"
                  maxLength={100}
                  value={editName}
                  onChange={(event) => setEditName(event.target.value)}
                  disabled={editingId !== null}
                  required
                />
              </div>

              <div className="form-group">
                <label htmlFor="edit-endpoint-url">Endpoint URL</label>
                <input
                  id="edit-endpoint-url"
                  type="url"
                  maxLength={2048}
                  value={editUrl}
                  onChange={(event) => setEditUrl(event.target.value)}
                  disabled={editingId !== null}
                  required
                />
              </div>

              <CheckIntervalField
                id="edit-endpoint"
                selection={editScheduleSelection}
                customInterval={editCustomInterval}
                onSelectionChange={setEditScheduleSelection}
                onCustomIntervalChange={setEditCustomInterval}
                disabled={editingId !== null}
              />

              {formError && <p className="form-error">{formError}</p>}

              <div className="modal-actions">
                <button
                  type="button"
                  className="modal-cancel"
                  onClick={closeEditModal}
                  disabled={editingId !== null}
                >
                  Cancel
                </button>

                <button
                  type="submit"
                  className="modal-submit"
                  disabled={editingId !== null}
                >
                  {editingId !== null ? "Saving..." : "Save Changes"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Add Endpoint Modal */}
      {showAddModal && (
        <div
          className="modal-overlay"
          onClick={closeAddModal}
        >
          <div
            className="modal"
            onClick={(event) => event.stopPropagation()}
          >
            <div className="modal-header">
              <h3>Add Endpoint</h3>

              <button
                className="modal-close"
                onClick={closeAddModal}
                disabled={submitting}
              >
                ×
              </button>
            </div>

            <form
              className="endpoint-form"
              onSubmit={handleSubmitEndpoint}
            >
              <div className="form-group">
                <label htmlFor="endpoint-name">Endpoint Name</label>
                <input
                  id="endpoint-name"
                  type="text"
                  placeholder="My API Server"
                  maxLength={100}
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label htmlFor="endpoint-url">Endpoint URL</label>
                <input
                  id="endpoint-url"
                  type="url"
                  placeholder="https://example.com"
                  maxLength={2048}
                  value={url}
                  onChange={(event) => setUrl(event.target.value)}
                  required
                />
              </div>

              <CheckIntervalField
                id="endpoint"
                selection={scheduleSelection}
                customInterval={customInterval}
                onSelectionChange={setScheduleSelection}
                onCustomIntervalChange={setCustomInterval}
                disabled={submitting}
              />

              {formError && (
                <p className="form-error">{formError}</p>
              )}

              <div className="modal-actions">
                <button
                  type="button"
                  className="modal-cancel"
                  onClick={closeAddModal}
                  disabled={submitting}
                >
                  Cancel
                </button>

                <button
                  type="submit"
                  className="modal-submit"
                  disabled={submitting}
                >
                  {submitting ? "Creating..." : "Create Endpoint"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Delete Confirmation Modal */}
      {endpointToDelete && (
        <div
          className="modal-overlay"
          onClick={closeDeleteModal}
        >
          <div
            className="modal delete-confirmation-modal"
            role="alertdialog"
            aria-modal="true"
            aria-labelledby="delete-modal-title"
            aria-describedby="delete-modal-description"
            onClick={(event) => event.stopPropagation()}
          >
            <div className="modal-header">
              <h3 id="delete-modal-title">Confirm Endpoint Deletion</h3>

              <button
                className="modal-close"
                onClick={closeDeleteModal}
                disabled={deletingId !== null}
                aria-label="Close confirmation"
              >
                ×
              </button>
            </div>

            <div className="delete-confirmation-content">
              <p>
                Are you sure you want to delete{" "}
                <strong>{endpointToDelete.name}</strong>?
              </p>

              <div
                className="delete-warning"
                id="delete-modal-description"
              >
                <strong>This action cannot be undone.</strong>
                <p>
                  Deleting this endpoint will also permanently delete
                  all its health check history.
                </p>
              </div>
            </div>

            <div className="modal-actions">
              <button
                type="button"
                className="modal-cancel"
                onClick={closeDeleteModal}
                disabled={deletingId !== null}
              >
                Cancel
              </button>

              <button
                type="button"
                className="delete-confirm-button"
                onClick={confirmDeleteEndpoint}
                disabled={deletingId !== null}
              >
                {deletingId !== null
                  ? "Deleting..."
                  : "Delete Endpoint"}
              </button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}

export default Endpoints;
