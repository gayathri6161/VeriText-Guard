import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { fetchAuditLogs } from "../services/adminService";
import { ApiClientError } from "../services/apiClient";
import type { AuditEventItem } from "../types/auth";

const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;

const AUDIT_ACTION_OPTIONS = [
  "USER_REGISTERED",
  "FACULTY_REGISTRATION_PENDING",
  "LOGIN_SUCCESS",
  "LOGIN_FAILED",
  "LOGIN_DENIED",
  "FACULTY_APPROVED",
  "FACULTY_REJECTED",
  "DOC_UPLOADED",
  "DOC_DELETED",
  "DOC_RETENTION_EXPIRED",
  "ANALYSIS_STARTED",
  "ANALYSIS_COMPLETED",
  "ANALYSIS_FAILED",
  "REPORT_DOWNLOADED",
  "FEEDBACK_SUBMITTED",
  "CORPUS_ENTRY_CREATED",
  "CORPUS_ENTRY_ENABLED",
  "CORPUS_ENTRY_DISABLED",
  "CONFIG_UPDATED",
  "ACCESS_DENIED"
] as const;

interface AuditFilterDraft {
  actionType: string;
  outcome: string;
  fromDate: string;
  toDate: string;
}

const EMPTY_AUDIT_FILTERS: AuditFilterDraft = {
  actionType: "",
  outcome: "",
  fromDate: "",
  toDate: ""
};

function formatDateTime(iso: string): string {
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return parsed.toLocaleString();
}

export function AdminAuditLogsPage() {
  const [events, setEvents] = useState<AuditEventItem[]>([]);
  const [draftFilters, setDraftFilters] =
    useState<AuditFilterDraft>(EMPTY_AUDIT_FILTERS);
  const [appliedFilters, setAppliedFilters] =
    useState<AuditFilterDraft>(EMPTY_AUDIT_FILTERS);

  const [page, setPage] = useState<number>(0);
  const [size, setSize] = useState<number>(20);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(0);

  const [loading, setLoading] = useState<boolean>(true);
  const [filterError, setFilterError] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadGenerationRef = useRef<number>(0);

  const loadLogs = useCallback(async () => {
    const gen = loadGenerationRef.current + 1;
    loadGenerationRef.current = gen;
    setLoading(true);
    setErrorMessage(null);

    try {
      const response = await fetchAuditLogs({
        actionType: appliedFilters.actionType || undefined,
        outcome: appliedFilters.outcome || undefined,
        fromDate: appliedFilters.fromDate
          ? `${appliedFilters.fromDate}T00:00:00.000Z`
          : undefined,
        toDate: appliedFilters.toDate
          ? `${appliedFilters.toDate}T23:59:59.999Z`
          : undefined,
        page,
        size
      });
      if (loadGenerationRef.current !== gen) {
        return;
      }
      const list = Array.isArray(response?.content) ? response.content : [];
      setEvents(list);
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
      setEvents([]);
      setTotalElements(0);
      setTotalPages(0);
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Failed to load audit logs."
      );
    } finally {
      if (loadGenerationRef.current === gen) {
        setLoading(false);
      }
    }
  }, [appliedFilters, page, size]);

  useEffect(() => {
    void loadLogs();
    return () => {
      loadGenerationRef.current += 1;
    };
  }, [loadLogs]);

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
    setDraftFilters(EMPTY_AUDIT_FILTERS);
    setPage(0);
    setAppliedFilters(EMPTY_AUDIT_FILTERS);
  };

  return (
    <section className="vtg-card vtg-card-wide" aria-labelledby="audit-heading">
      <div className="vtg-report-header">
        <div>
          <h1 id="audit-heading">Security &amp; Operational Audit Logs</h1>
          <p className="vtg-subtitle">
            Chronological, read-only audit trail of authentication, role,
            document-lifecycle, corpus, and runtime configuration events.
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading}
            onClick={() => void loadLogs()}
          >
            Refresh
          </button>
        </div>
      </div>

      {filterError && (
        <div className="vtg-alert-error" role="alert">
          {filterError}
        </div>
      )}

      <form onSubmit={handleApplyFilters} className="vtg-filters" noValidate>
        <label htmlFor="audit-action-type">
          Action Type
          <select
            id="audit-action-type"
            value={draftFilters.actionType}
            onChange={(e) =>
              setDraftFilters((prev) => ({
                ...prev,
                actionType: e.target.value
              }))
            }
          >
            <option value="">All Actions</option>
            {AUDIT_ACTION_OPTIONS.map((action) => (
              <option key={action} value={action}>
                {action}
              </option>
            ))}
          </select>
        </label>

        <label htmlFor="audit-outcome">
          Outcome
          <select
            id="audit-outcome"
            value={draftFilters.outcome}
            onChange={(e) =>
              setDraftFilters((prev) => ({ ...prev, outcome: e.target.value }))
            }
          >
            <option value="">All Outcomes</option>
            <option value="SUCCESS">SUCCESS</option>
            <option value="DENIED">DENIED</option>
            <option value="FAILURE">FAILURE</option>
          </select>
        </label>

        <label htmlFor="audit-from-date">
          From Date
          <input
            id="audit-from-date"
            type="date"
            value={draftFilters.fromDate}
            onChange={(e) =>
              setDraftFilters((prev) => ({ ...prev, fromDate: e.target.value }))
            }
          />
        </label>

        <label htmlFor="audit-to-date">
          To Date
          <input
            id="audit-to-date"
            type="date"
            value={draftFilters.toDate}
            onChange={(e) =>
              setDraftFilters((prev) => ({ ...prev, toDate: e.target.value }))
            }
          />
        </label>

        <label htmlFor="audit-page-size">
          Page Size
          <select
            id="audit-page-size"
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

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          <p className="vtg-alert-text">{errorMessage}</p>
          <div className="vtg-actions">
            <button
              type="button"
              className="vtg-btn-primary vtg-btn-sm"
              onClick={() => void loadLogs()}
            >
              Retry
            </button>
          </div>
        </div>
      )}

      {loading ? (
        <div className="vtg-notice" role="status" aria-busy="true">
          Loading audit events...
        </div>
      ) : events.length === 0 ? (
        <p className="vtg-empty">No audit events match the current filters.</p>
      ) : (
        <>
          <div className="vtg-table-wrap">
            <table className="vtg-table">
              <thead>
                <tr>
                  <th scope="col">Timestamp</th>
                  <th scope="col">Actor</th>
                  <th scope="col">Action &amp; Target</th>
                  <th scope="col">Outcome</th>
                  <th scope="col">Details</th>
                </tr>
              </thead>
              <tbody>
                {events.map((ev) => (
                  <tr key={ev.auditEventId}>
                    <td>{formatDateTime(ev.occurredAt)}</td>
                    <td>
                      <div>{ev.actorRole}</div>
                      {ev.actorUserId && (
                        <div className="vtg-hint">
                          <code>{ev.actorUserId}</code>
                        </div>
                      )}
                    </td>
                    <td>
                      <div>
                        <strong>{ev.actionType}</strong>
                      </div>
                      {ev.targetEntityType && (
                        <div className="vtg-hint">
                          {ev.targetEntityType}
                          {ev.targetEntityId ? `: ${ev.targetEntityId}` : ""}
                        </div>
                      )}
                    </td>
                    <td>
                      <span className={`vtg-status outcome-${ev.outcome}`}>
                        {ev.outcome}
                      </span>
                    </td>
                    <td>{ev.detailsSummary ?? "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="vtg-pagination">
            <span className="vtg-hint">
              Page {page + 1} of {Math.max(1, totalPages)} ({totalElements}{" "}
              total {totalElements === 1 ? "event" : "events"})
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
