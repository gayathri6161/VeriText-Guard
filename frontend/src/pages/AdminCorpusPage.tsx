import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type FormEvent
} from "react";
import {
  createCorpusEntry,
  fetchCorpusEntries,
  updateCorpusEntryStatus
} from "../services/adminService";
import { ApiClientError } from "../services/apiClient";
import type { CorpusEntry, CorpusSourceType } from "../types/admin";

const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;

const SOURCE_TYPES: CorpusSourceType[] = [
  "PUBLIC_DOMAIN",
  "OPEN_LICENSE",
  "SYNTHETIC",
  "EXPLICITLY_CONSENTED"
];

interface CreateCorpusDraft {
  externalDocCode: string;
  title: string;
  datasetCategory: string;
  sourceType: CorpusSourceType;
  licenseStatus: string;
  sourceUrlOrRef: string;
  indexedText: string;
  enabled: boolean;
}

const INITIAL_DRAFT: CreateCorpusDraft = {
  externalDocCode: "",
  title: "",
  datasetCategory: "",
  sourceType: "SYNTHETIC",
  licenseStatus: "",
  sourceUrlOrRef: "",
  indexedText: "",
  enabled: true
};

function formatDateTime(iso: string): string {
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return parsed.toLocaleString();
}

export function AdminCorpusPage() {
  const [entries, setEntries] = useState<CorpusEntry[]>([]);
  const [sourceTypeFilter, setSourceTypeFilter] = useState<
    "" | CorpusSourceType
  >("");
  const [enabledFilter, setEnabledFilter] = useState<
    "all" | "enabled" | "disabled"
  >("all");
  const [search, setSearch] = useState<string>("");
  const [page, setPage] = useState<number>(0);
  const [size, setSize] = useState<number>(20);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(0);

  const [loading, setLoading] = useState<boolean>(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [feedbackMessage, setFeedbackMessage] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [busyEntryId, setBusyEntryId] = useState<string | null>(null);
  const [confirmToggleId, setConfirmToggleId] = useState<string | null>(null);

  const [showCreateForm, setShowCreateForm] = useState<boolean>(false);
  const [draft, setDraft] = useState<CreateCorpusDraft>(INITIAL_DRAFT);
  const [creating, setCreating] = useState<boolean>(false);
  const [createValidationError, setCreateValidationError] = useState<
    string | null
  >(null);

  const actionLockRef = useRef<boolean>(false);
  const loadGenerationRef = useRef<number>(0);

  const loadCorpus = useCallback(async () => {
    const gen = loadGenerationRef.current + 1;
    loadGenerationRef.current = gen;
    setLoading(true);
    setErrorMessage(null);

    try {
      const enabledOnly =
        enabledFilter === "all" ? undefined : enabledFilter === "enabled";
      const response = await fetchCorpusEntries({
        sourceType: sourceTypeFilter || undefined,
        enabledOnly,
        search: search.trim() || undefined,
        page,
        size
      });
      if (loadGenerationRef.current !== gen) {
        return;
      }
      const list = Array.isArray(response?.content) ? response.content : [];
      setEntries(list);
      setTotalElements(
        typeof response?.totalElements === "number"
          ? response.totalElements
          : list.length
      );
      setTotalPages(
        typeof response?.totalPages === "number" ? response.totalPages : 0
      );
    } catch (err) {
      if (loadGenerationRef.current !== gen) {
        return;
      }
      setEntries([]);
      setTotalElements(0);
      setTotalPages(0);
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Failed to load reference corpus entries."
      );
    } finally {
      if (loadGenerationRef.current === gen) {
        setLoading(false);
      }
    }
  }, [sourceTypeFilter, enabledFilter, search, page, size]);

  useEffect(() => {
    void loadCorpus();
    return () => {
      loadGenerationRef.current += 1;
    };
  }, [loadCorpus]);

  const handleToggleEnabled = async (entry: CorpusEntry) => {
    if (actionLockRef.current || busyEntryId !== null) {
      return;
    }
    actionLockRef.current = true;
    setBusyEntryId(entry.corpusEntryId);
    setFeedbackMessage(null);
    setActionError(null);

    const nextEnabled = !entry.enabled;
    try {
      const updated = await updateCorpusEntryStatus(
        entry.corpusEntryId,
        nextEnabled
      );
      setEntries((prev) =>
        prev.map((item) =>
          item.corpusEntryId === updated.corpusEntryId ? updated : item
        )
      );
      setConfirmToggleId(null);
      setFeedbackMessage(
        `${updated.externalDocCode} is now ${
          updated.enabled ? "ENABLED" : "DISABLED"
        }.`
      );
    } catch (err) {
      setActionError(
        err instanceof ApiClientError
          ? err.message
          : "Unable to update corpus entry status."
      );
    } finally {
      actionLockRef.current = false;
      setBusyEntryId(null);
    }
  };

  const handleCreateEntry = async (e: FormEvent) => {
    e.preventDefault();
    if (actionLockRef.current || creating) {
      return;
    }

    setCreateValidationError(null);
    setActionError(null);
    setFeedbackMessage(null);

    if (
      !draft.externalDocCode.trim() ||
      !draft.title.trim() ||
      !draft.datasetCategory.trim() ||
      !draft.licenseStatus.trim() ||
      !draft.sourceUrlOrRef.trim() ||
      !draft.indexedText.trim()
    ) {
      setCreateValidationError(
        "All required corpus provenance fields and indexed text must be provided."
      );
      return;
    }

    if (draft.externalDocCode.trim().length > 64) {
      setCreateValidationError(
        "External document code cannot exceed 64 characters."
      );
      return;
    }

    actionLockRef.current = true;
    setCreating(true);
    try {
      const created = await createCorpusEntry({
        externalDocCode: draft.externalDocCode.trim(),
        title: draft.title.trim(),
        datasetCategory: draft.datasetCategory.trim(),
        sourceType: draft.sourceType,
        licenseStatus: draft.licenseStatus.trim(),
        sourceUrlOrRef: draft.sourceUrlOrRef.trim(),
        indexedText: draft.indexedText,
        enabled: draft.enabled
      });
      setDraft(INITIAL_DRAFT);
      setShowCreateForm(false);
      setPage(0);
      setFeedbackMessage(
        `Added reference corpus entry ${created.externalDocCode}.`
      );
      void loadCorpus();
    } catch (err) {
      setActionError(
        err instanceof ApiClientError
          ? err.message
          : "Unable to create corpus entry."
      );
    } finally {
      actionLockRef.current = false;
      setCreating(false);
    }
  };

  return (
    <section
      className="vtg-card vtg-card-wide"
      aria-labelledby="admin-corpus-heading"
    >
      <div className="vtg-report-header">
        <div>
          <h1 id="admin-corpus-heading">Reference Corpus Management</h1>
          <p className="vtg-subtitle">
            Manage verified reference corpus provenance metadata and active
            availability for plagiarism comparisons.
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-primary"
            onClick={() => {
              setCreateValidationError(null);
              setShowCreateForm((v) => !v);
            }}
          >
            {showCreateForm ? "Cancel New Entry" : "Add Corpus Entry"}
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading}
            onClick={() => void loadCorpus()}
          >
            Refresh
          </button>
        </div>
      </div>

      <div className="vtg-notice" role="note">
        Existing corpus entries display provenance metadata only; stored prose
        and corpus deletion are not exposed by backend APIs. Disabling all
        entries prevents new plagiarism analyses from starting.
      </div>

      {feedbackMessage && (
        <div className="vtg-alert-success vtg-section-gap" role="status">
          {feedbackMessage}
        </div>
      )}

      {actionError && (
        <div className="vtg-alert-error vtg-section-gap" role="alert">
          {actionError}
        </div>
      )}

      {showCreateForm && (
        <form
          onSubmit={handleCreateEntry}
          className="vtg-report-panel vtg-section-gap vtg-form"
          noValidate
        >
          <h2>Add Verified Corpus Entry</h2>

          {createValidationError && (
            <div className="vtg-alert-error" role="alert">
              {createValidationError}
            </div>
          )}

          <div className="vtg-filters">
            <label htmlFor="corpus-code">
              External Document Code
              <input
                id="corpus-code"
                type="text"
                maxLength={64}
                value={draft.externalDocCode}
                disabled={creating}
                onChange={(e) =>
                  setDraft((p) => ({ ...p, externalDocCode: e.target.value }))
                }
                placeholder="e.g., VTG-SYN-005"
              />
            </label>

            <label htmlFor="corpus-title">
              Title
              <input
                id="corpus-title"
                type="text"
                maxLength={255}
                value={draft.title}
                disabled={creating}
                onChange={(e) =>
                  setDraft((p) => ({ ...p, title: e.target.value }))
                }
              />
            </label>

            <label htmlFor="corpus-category">
              Dataset Category
              <input
                id="corpus-category"
                type="text"
                maxLength={64}
                value={draft.datasetCategory}
                disabled={creating}
                onChange={(e) =>
                  setDraft((p) => ({ ...p, datasetCategory: e.target.value }))
                }
                placeholder="e.g., plagiarism-originals"
              />
            </label>

            <label htmlFor="corpus-source-type">
              Source Type
              <select
                id="corpus-source-type"
                value={draft.sourceType}
                disabled={creating}
                onChange={(e) =>
                  setDraft((p) => ({
                    ...p,
                    sourceType: e.target.value as CorpusSourceType
                  }))
                }
              >
                {SOURCE_TYPES.map((st) => (
                  <option key={st} value={st}>
                    {st}
                  </option>
                ))}
              </select>
            </label>

            <label htmlFor="corpus-license">
              License / Permission Status
              <input
                id="corpus-license"
                type="text"
                maxLength={128}
                value={draft.licenseStatus}
                disabled={creating}
                onChange={(e) =>
                  setDraft((p) => ({ ...p, licenseStatus: e.target.value }))
                }
                placeholder="e.g., Synthetic Capstone Sample"
              />
            </label>

            <label htmlFor="corpus-ref">
              Source URL or Reference
              <input
                id="corpus-ref"
                type="text"
                maxLength={512}
                value={draft.sourceUrlOrRef}
                disabled={creating}
                onChange={(e) =>
                  setDraft((p) => ({ ...p, sourceUrlOrRef: e.target.value }))
                }
              />
            </label>
          </div>

          <div className="vtg-field">
            <label htmlFor="corpus-indexed-text">
              Reference Text to Index
            </label>
            <textarea
              id="corpus-indexed-text"
              rows={4}
              value={draft.indexedText}
              disabled={creating}
              onChange={(e) =>
                setDraft((p) => ({ ...p, indexedText: e.target.value }))
              }
            />
          </div>

          <label className="vtg-radio">
            <input
              type="checkbox"
              checked={draft.enabled}
              disabled={creating}
              onChange={(e) =>
                setDraft((p) => ({ ...p, enabled: e.target.checked }))
              }
            />
            Enable entry immediately for plagiarism comparisons
          </label>

          <div className="vtg-actions">
            <button
              type="submit"
              className="vtg-btn-primary"
              disabled={creating}
            >
              {creating ? "Creating Entry..." : "Save Corpus Entry"}
            </button>
          </div>
        </form>
      )}

      <div className="vtg-filters vtg-section-gap">
        <label htmlFor="corpus-filter-source">
          Source Type
          <select
            id="corpus-filter-source"
            value={sourceTypeFilter}
            onChange={(e) => {
              setPage(0);
              setSourceTypeFilter(e.target.value as "" | CorpusSourceType);
            }}
          >
            <option value="">All Source Types</option>
            {SOURCE_TYPES.map((st) => (
              <option key={st} value={st}>
                {st}
              </option>
            ))}
          </select>
        </label>

        <label htmlFor="corpus-filter-enabled">
          Availability
          <select
            id="corpus-filter-enabled"
            value={enabledFilter}
            onChange={(e) => {
              setPage(0);
              setEnabledFilter(
                e.target.value as "all" | "enabled" | "disabled"
              );
            }}
          >
            <option value="all">All Entries</option>
            <option value="enabled">Enabled Only</option>
            <option value="disabled">Disabled Only</option>
          </select>
        </label>

        <label htmlFor="corpus-filter-search">
          Search
          <input
            id="corpus-filter-search"
            type="search"
            placeholder="Code or title..."
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
          />
        </label>

        <label htmlFor="corpus-page-size">
          Page Size
          <select
            id="corpus-page-size"
            value={size}
            onChange={(e) => {
              setPage(0);
              setSize(Number(e.target.value));
            }}
          >
            {PAGE_SIZE_OPTIONS.map((opt) => (
              <option key={opt} value={opt}>
                {opt} per page
              </option>
            ))}
          </select>
        </label>
      </div>

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          <p className="vtg-alert-text">{errorMessage}</p>
          <div className="vtg-actions">
            <button
              type="button"
              className="vtg-btn-primary vtg-btn-sm"
              onClick={() => void loadCorpus()}
            >
              Retry
            </button>
          </div>
        </div>
      )}

      {loading ? (
        <div className="vtg-notice" role="status" aria-busy="true">
          Loading reference corpus metadata...
        </div>
      ) : entries.length === 0 ? (
        <p className="vtg-empty">
          No reference corpus entries match the current filters.
        </p>
      ) : (
        <>
          <div className="vtg-table-wrap">
            <table className="vtg-table">
              <thead>
                <tr>
                  <th scope="col">Code &amp; Title</th>
                  <th scope="col">Source &amp; License</th>
                  <th scope="col">Status</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {entries.map((entry) => {
                  const isBusy = busyEntryId === entry.corpusEntryId;
                  return (
                    <tr key={entry.corpusEntryId}>
                      <td>
                        <div>
                          <code>{entry.externalDocCode}</code> ·{" "}
                          <strong>{entry.title}</strong>
                        </div>
                        <div className="vtg-hint">
                          Category: {entry.datasetCategory} · Ingested:{" "}
                          {formatDateTime(entry.ingestedAt)}
                        </div>
                      </td>
                      <td>
                        <div>{entry.sourceType}</div>
                        <div className="vtg-hint">{entry.licenseStatus}</div>
                        <div className="vtg-hint">{entry.sourceUrlOrRef}</div>
                      </td>
                      <td>
                        <span
                          className={`vtg-status ${
                            entry.enabled ? "status-ACTIVE" : "status-DEACTIVATED"
                          }`}
                        >
                          {entry.enabled ? "ENABLED" : "DISABLED"}
                        </span>
                      </td>
                      <td>
                        <div className="vtg-table-actions vtg-actions-wrap">
                          {confirmToggleId === entry.corpusEntryId ? (
                            <>
                              <button
                                type="button"
                                className={
                                  entry.enabled
                                    ? "vtg-btn-danger vtg-btn-sm"
                                    : "vtg-btn-primary vtg-btn-sm"
                                }
                                disabled={isBusy}
                                onClick={() => void handleToggleEnabled(entry)}
                              >
                                {isBusy
                                  ? "Updating..."
                                  : entry.enabled
                                    ? "Confirm Disable"
                                    : "Confirm Enable"}
                              </button>
                              <button
                                type="button"
                                className="vtg-btn-secondary vtg-btn-sm"
                                disabled={isBusy}
                                onClick={() => setConfirmToggleId(null)}
                              >
                                Cancel
                              </button>
                            </>
                          ) : (
                            <button
                              type="button"
                              className="vtg-btn-secondary vtg-btn-sm"
                              disabled={isBusy}
                              onClick={() =>
                                setConfirmToggleId(entry.corpusEntryId)
                              }
                            >
                              {entry.enabled ? "Disable" : "Enable"}
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          <div className="vtg-pagination">
            <span className="vtg-hint">
              Page {page + 1} of {Math.max(1, totalPages)} ({totalElements}{" "}
              total {totalElements === 1 ? "entry" : "entries"})
            </span>
            <div className="vtg-actions">
              <button
                type="button"
                className="vtg-btn-secondary vtg-btn-sm"
                disabled={page <= 0 || loading}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </button>
              <button
                type="button"
                className="vtg-btn-secondary vtg-btn-sm"
                disabled={totalPages === 0 || page + 1 >= totalPages || loading}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </button>
            </div>
          </div>
        </>
      )}
    </section>
  );
}
