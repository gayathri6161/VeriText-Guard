import { useCallback, useEffect, useState } from "react";
import { ApiClientError } from "../services/apiClient";
import { fetchAuditLogs } from "../services/adminService";
import type { AuditEventItem } from "../types/auth";

export function AdminAuditLogsPage() {
  const [events, setEvents] = useState<AuditEventItem[]>([]);
  const [actionType, setActionType] = useState("");
  const [outcome, setOutcome] = useState("");
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const response = await fetchAuditLogs({
        actionType: actionType || undefined,
        outcome: outcome || undefined,
        page: 0,
        size: 20
      });
      setEvents(response.content);
    } catch (err) {
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Failed to load audit logs."
      );
    } finally {
      setLoading(false);
    }
  }, [actionType, outcome]);

  useEffect(() => {
    void loadLogs();
  }, [loadLogs]);

  return (
    <section className="vtg-card vtg-card-wide" aria-labelledby="audit-heading">
      <h1 id="audit-heading">Security &amp; Operational Audit Logs</h1>
      <p className="vtg-subtitle">
        Chronological, read-only audit trail of authentication, role, and
        approval events.
      </p>

      <div className="vtg-filters">
        <label>
          Action Type
          <select
            value={actionType}
            onChange={(e) => setActionType(e.target.value)}
          >
            <option value="">All Actions</option>
            <option value="USER_REGISTERED">USER_REGISTERED</option>
            <option value="FACULTY_REGISTRATION_PENDING">
              FACULTY_REGISTRATION_PENDING
            </option>
            <option value="LOGIN_SUCCESS">LOGIN_SUCCESS</option>
            <option value="LOGIN_FAILED">LOGIN_FAILED</option>
            <option value="LOGIN_DENIED">LOGIN_DENIED</option>
            <option value="FACULTY_APPROVED">FACULTY_APPROVED</option>
            <option value="FACULTY_REJECTED">FACULTY_REJECTED</option>
            <option value="ACCESS_DENIED">ACCESS_DENIED</option>
          </select>
        </label>

        <label>
          Outcome
          <select
            value={outcome}
            onChange={(e) => setOutcome(e.target.value)}
          >
            <option value="">All Outcomes</option>
            <option value="SUCCESS">SUCCESS</option>
            <option value="DENIED">DENIED</option>
            <option value="FAILURE">FAILURE</option>
          </select>
        </label>
      </div>

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          {errorMessage}
        </div>
      )}

      {loading ? (
        <p>Loading audit events...</p>
      ) : events.length === 0 ? (
        <p className="vtg-empty">No audit events match the current filters.</p>
      ) : (
        <div className="vtg-table-wrap">
          <table className="vtg-table">
            <thead>
              <tr>
                <th>Timestamp</th>
                <th>Actor Role</th>
                <th>Action</th>
                <th>Outcome</th>
                <th>Details</th>
              </tr>
            </thead>
            <tbody>
              {events.map((ev) => (
                <tr key={ev.auditEventId}>
                  <td>{ev.occurredAt}</td>
                  <td>{ev.actorRole}</td>
                  <td>{ev.actionType}</td>
                  <td>{ev.outcome}</td>
                  <td>{ev.detailsSummary ?? "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
