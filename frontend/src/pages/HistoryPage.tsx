import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { useAuth } from "../context/AuthContext";
import { getDefaultHomeForRole } from "../routes";
import { fetchHistory } from "../services/analysisService";
import { ApiClientError } from "../services/apiClient";
import type { HistoryItem, HistoryQuery, JobStatus } from "../types/analysis";

interface HistoryPageProps {
  onNavigate: (path: string) => void;
}

const VALID_PAGE_SIZES = [10, 20, 50] as const;

interface HistoryFilterState {
  search: string;
  status: "" | JobStatus;
  fromDate: string;
  toDate: string;
}

const EMPTY_FILTERS: HistoryFilterState = {
  search: "",
  status: "",
  fromDate: "",
  toDate: ""
};

function toUtcStartIso(dateInput: string): string | undefined {
  if (!dateInput) {
    return undefined;
  }
  return `${dateInput}T00:00:00.000Z`;
}

function toUtcEndIso(dateInput: string): string | undefined {
  if (!dateInput) {
    return undefined;
  }
  return `${dateInput}T23:59:59.999Z`;
}

function formatDateTime(iso: string | null | undefined): string {
  if (!iso) {
    return "—";
  }
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return parsed.toLocaleString();
}

export function HistoryPage({ onNavigate }: HistoryPageProps) {
  const { user } = useAuth();
  const dashboardPath = user ? getDefaultHomeForRole(user.roleName) : "/";

  const [draftFilters, setDraftFilters] = useState<HistoryFilterState>(EMPTY_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState<HistoryFilterState>(EMPTY_FILTERS);
  const [page, setPage] = useState<number>(0);
  const [size, setSize] = useState<number>(20);

  const [items, setItems] = useState<HistoryItem[]>([]);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(0);
  const [loading, setLoading] = useState<boolean>(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [filterError, setFilterError] = useState<string | null>(null);

  const activeRequestRef = useRef<number>(0);

  const loadHistory = useCallback(
    async (
      filters: HistoryFilterState,
      targetPage: number,
      targetSize: number
    ) => {
      const reqId = activeRequestRef.current + 1;
      activeRequestRef.current = reqId;
      setLoading(true);
      setErrorMessage(null);

      const query: HistoryQuery = {
        page: Math.max(0, targetPage),
        size: Math.min(Math.max(1, targetSize), 100)
      };
      if (filters.search.trim()) {
        query.search = filters.search.trim();
      }
      if (filters.status) {
        query.status = filters.status;
      }
      if (filters.fromDate) {
        query.fromDate = toUtcStartIso(filters.fromDate);
      }
      if (filters.toDate) {
        query.toDate = toUtcEndIso(filters.toDate);
      }

      try {
        const result = await fetchHistory(query);
        if (activeRequestRef.current !== reqId) {
          return;
        }
        const safeItems = Array.isArray(result?.content) ? result.content : [];
        setItems(safeItems);
        setTotalElements(
          typeof result?.totalElements === "number" ? result.totalElements : safeItems.length
        );
        setTotalPages(
          typeof result?.totalPages === "number" ? result.totalPages : 0
        );
      } catch (err) {
        if (activeRequestRef.current !== reqId) {
          return;
        }
        setItems([]);
        setTotalElements(0);
        setTotalPages(0);
        if (err instanceof ApiClientError) {
          setErrorMessage(err.message);
        } else {
          setErrorMessage("Unable to load analysis history. Please try again.");
        }
      } finally {
        if (activeRequestRef.current === reqId) {
          setLoading(false);
        }
      }
    },
    []
  );

  useEffect(() => {
    void loadHistory(appliedFilters, page, size);
    return () => {
      activeRequestRef.current += 1;
    };
  }, [appliedFilters, page, size, loadHistory]);

  const handleApplyFilters = (e: FormEvent) => {
    e.preventDefault();
    setFilterError(null);

    if (
      draftFilters.fromDate &&
      draftFilters.toDate &&
      draftFilters.fromDate > draftFilters.toDate
    ) {
      setFilterError("From date must not be after To date.");
      return;
    }

    setPage(0);
    setAppliedFilters({ ...draftFilters });
  };

  const handleResetFilters = () => {
    setFilterError(null);
    setDraftFilters(EMPTY_FILTERS);
    setPage(0);
    setAppliedFilters(EMPTY_FILTERS);
  };

  const handlePageSizeChange = (nextSize: number) => {
    const bounded = Math.min(Math.max(1, nextSize), 100);
    setSize(bounded);
    setPage(0);
  };

  return (
    <section className="vtg-card vtg-card-wide" aria-labelledby="history-heading">
      <div className="vtg-report-header">
        <div>
          <h1 id="history-heading">Analysis History</h1>
          <p className="vtg-subtitle">
            {user?.roleName === "ROLE_FACULTY"
              ? "View your uploaded documents and student submissions explicitly shared with you."
              : "View your uploaded documents, processing states, and combined analysis reports."}
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-primary"
            onClick={() => onNavigate("/upload")}
          >
            Upload Document
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading}
            onClick={() => void loadHistory(appliedFilters, page, size)}
          >
            Refresh
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() => onNavigate(dashboardPath)}
          >
            Back to Dashboard
          </button>
        </div>
      </div>

      {filterError && (
        <div className="vtg-alert-error" role="alert">
          {filterError}
        </div>
      )}

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          <p className="vtg-alert-text">{errorMessage}</p>
        </div>
      )}

      <form onSubmit={handleApplyFilters} className="vtg-filters" noValidate>
        <label htmlFor="history-search">
          Search
          <input
            id="history-search"
            type="text"
            value={draftFilters.search}
            onChange={(e) =>
              setDraftFilters((prev) => ({ ...prev, search: e.target.value }))
            }
            placeholder="Title, filename, or tag"
          />
        </label>

        <label htmlFor="history-status">
          Job Status
          <select
            id="history-status"
            value={draftFilters.status}
            onChange={(e) =>
              setDraftFilters((prev) => ({
                ...prev,
                status: e.target.value as "" | JobStatus
              }))
            }
          >
            <option value="">All statuses</option>
            <option value="PENDING">PENDING</option>
            <option value="PROCESSING">PROCESSING</option>
            <option value="COMPLETED">COMPLETED</option>
            <option value="FAILED">FAILED</option>
          </select>
        </label>

        <label htmlFor="history-from-date">
          From Date
          <input
            id="history-from-date"
            type="date"
            value={draftFilters.fromDate}
            onChange={(e) =>
              setDraftFilters((prev) => ({ ...prev, fromDate: e.target.value }))
            }
          />
        </label>

        <label htmlFor="history-to-date">
          To Date
          <input
            id="history-to-date"
            type="date"
            value={draftFilters.toDate}
            onChange={(e) =>
              setDraftFilters((prev) => ({ ...prev, toDate: e.target.value }))
            }
          />
        </label>

        <label htmlFor="history-page-size">
          Page Size
          <select
            id="history-page-size"
            value={size}
            onChange={(e) => handlePageSizeChange(Number(e.target.value))}
          >
            {VALID_PAGE_SIZES.map((option) => (
              <option key={option} value={option}>
                {option} per page
              </option>
            ))}
          </select>
        </label>

        <div className="vtg-filter-buttons">
          <button type="submit" className="vtg-btn-primary">
            Apply Filters
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={handleResetFilters}
          >
            Reset
          </button>
        </div>
      </form>

      {loading ? (
        <div className="vtg-notice" role="status" aria-busy="true">
          Loading document history...
        </div>
      ) : items.length === 0 ? (
        <div className="vtg-notice" role="status">
          <p className="vtg-alert-text">
            No history entries match your current view.
          </p>
          <div className="vtg-actions">
            <button
              type="button"
              className="vtg-btn-primary vtg-btn-sm"
              onClick={() => onNavigate("/upload")}
            >
              Upload Your First Document
            </button>
          </div>
        </div>
      ) : (
        <>
          <div className="vtg-table-wrap">
            <table className="vtg-table">
              <thead>
                <tr>
                  <th scope="col">Document</th>
                  <th scope="col">Submitted</th>
                  <th scope="col">Status</th>
                  <th scope="col">Corpus Similarity</th>
                  <th scope="col">AI Heuristic</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {items.map((item) => {
                  const statusValue = item.jobStatus ?? item.validationStatus;
                  return (
                    <tr key={`${item.documentId}:${item.jobId ?? "none"}`}>
                      <td>
                        <div>
                          <strong>{item.documentTitle}</strong>{" "}
                          <span className="vtg-badge-light">
                            .{item.declaredExtension}
                          </span>
                          {item.sharedWithCurrentUser && (
                            <span className="vtg-badge-shared">
                              Shared with you
                            </span>
                          )}
                        </div>
                        <div className="vtg-hint">
                          Doc ID: <code>{item.documentId}</code>
                          {item.courseOrContextTag
                            ? ` · ${item.courseOrContextTag}`
                            : ""}
                        </div>
                      </td>
                      <td>
                        <div>{formatDateTime(item.uploadedAt)}</div>
                        {item.analyzedAt && (
                          <div className="vtg-hint">
                            Analyzed: {formatDateTime(item.analyzedAt)}
                          </div>
                        )}
                      </td>
                      <td>
                        <span className={`vtg-status status-${statusValue}`}>
                          {statusValue}
                        </span>
                      </td>
                      <td>
                        {item.overallSimilarityPct !== null ? (
                          <div>
                            <strong>{item.overallSimilarityPct}%</strong>
                            {item.similarityBand && (
                              <div className="vtg-hint">{item.similarityBand}</div>
                            )}
                          </div>
                        ) : (
                          "—"
                        )}
                      </td>
                      <td>
                        {item.aiLikelihoodScore !== null ? (
                          <div>
                            <strong>{item.aiLikelihoodScore} / 100</strong>
                            {item.likelihoodBand && (
                              <div className="vtg-hint">{item.likelihoodBand}</div>
                            )}
                          </div>
                        ) : (
                          "—"
                        )}
                      </td>
                      <td>
                        <div className="vtg-table-actions">
                          {item.reportId && item.jobStatus === "COMPLETED" ? (
                            <button
                              type="button"
                              className="vtg-btn-primary vtg-btn-sm"
                              onClick={() =>
                                onNavigate(
                                  `/reports/${encodeURIComponent(item.reportId!)}`
                                )
                              }
                            >
                              View Report
                            </button>
                          ) : item.jobId ? (
                            <button
                              type="button"
                              className="vtg-btn-secondary vtg-btn-sm"
                              onClick={() =>
                                onNavigate(
                                  `/jobs/${encodeURIComponent(item.jobId!)}`
                                )
                              }
                            >
                              View Job Status
                            </button>
                          ) : (
                            <span className="vtg-hint">No job queued</span>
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
              Page {page + 1} of {Math.max(1, totalPages)} ({totalElements} total{" "}
              {totalElements === 1 ? "document" : "documents"})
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
