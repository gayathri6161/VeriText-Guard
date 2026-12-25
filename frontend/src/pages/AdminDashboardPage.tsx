import { useCallback, useEffect, useRef, useState } from "react";
import { useAuth } from "../context/AuthContext";
import { fetchAdminMetrics } from "../services/adminService";
import { ApiClientError } from "../services/apiClient";
import type { AdminMetrics } from "../types/admin";

interface AdminDashboardPageProps {
  onNavigate?: (path: string) => void;
}

const JOB_STATUS_ORDER = ["PENDING", "PROCESSING", "COMPLETED", "FAILED"] as const;

export function AdminDashboardPage({ onNavigate }: AdminDashboardPageProps) {
  const { user } = useAuth();
  const navigate = useCallback(
    (path: string) => {
      if (onNavigate) {
        onNavigate(path);
      } else if (typeof window !== "undefined") {
        window.history.pushState({}, "", path);
      }
    },
    [onNavigate]
  );

  const [metrics, setMetrics] = useState<AdminMetrics | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const generationRef = useRef<number>(0);

  const loadMetrics = useCallback(async () => {
    const gen = generationRef.current + 1;
    generationRef.current = gen;
    setLoading(true);
    setErrorMessage(null);

    try {
      const data = await fetchAdminMetrics();
      if (generationRef.current !== gen) {
        return;
      }
      if (data && typeof data === "object" && "totalUsers" in data) {
        setMetrics(data);
      } else {
        setMetrics(null);
      }
    } catch (err) {
      if (generationRef.current !== gen) {
        return;
      }
      setMetrics(null);
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Unable to load administrator system metrics. Please try again."
      );
    } finally {
      if (generationRef.current === gen) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    void loadMetrics();
    return () => {
      generationRef.current += 1;
    };
  }, [loadMetrics]);

  const jobStatusEntries = metrics?.jobsByStatus
    ? Object.entries(metrics.jobsByStatus)
    : [];

  return (
    <section
      className="vtg-card vtg-card-wide"
      aria-labelledby="admin-heading"
    >
      <div className="vtg-report-header">
        <div>
          <h1 id="admin-heading">Administrator Governance Dashboard</h1>
          <p className="vtg-subtitle">
            Signed in as <strong>{user?.fullName}</strong> ({user?.email}).
            Access is strictly metadata-scoped and audited; private document text
            and academic reports are never exposed to administrators.
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading}
            onClick={() => void loadMetrics()}
          >
            Refresh Metrics
          </button>
        </div>
      </div>

      <div className="vtg-actions vtg-section-gap" aria-label="Governance navigation">
        <button
          type="button"
          className="vtg-btn-primary"
          onClick={() => navigate("/admin/users")}
        >
          Manage Users &amp; Faculty Approvals
        </button>
        <button
          type="button"
          className="vtg-btn-secondary"
          onClick={() => navigate("/admin/jobs")}
        >
          Monitor Processing Jobs
        </button>
        <button
          type="button"
          className="vtg-btn-secondary"
          onClick={() => navigate("/admin/corpus")}
        >
          Reference Corpus
        </button>
        <button
          type="button"
          className="vtg-btn-secondary"
          onClick={() => navigate("/admin/config")}
        >
          Runtime Configuration
        </button>
        <button
          type="button"
          className="vtg-btn-secondary"
          onClick={() => navigate("/admin/audit-logs")}
        >
          View Audit Logs
        </button>
      </div>

      {loading ? (
        <div className="vtg-notice vtg-section-gap" role="status" aria-busy="true">
          Loading aggregate system metrics...
        </div>
      ) : errorMessage ? (
        <div className="vtg-alert-error vtg-section-gap" role="alert">
          <p className="vtg-alert-text">{errorMessage}</p>
          <div className="vtg-actions">
            <button
              type="button"
              className="vtg-btn-primary vtg-btn-sm"
              onClick={() => void loadMetrics()}
            >
              Retry
            </button>
          </div>
        </div>
      ) : !metrics ? (
        <div className="vtg-notice vtg-section-gap" role="status">
          No aggregate system metrics are currently available.
        </div>
      ) : (
        <>
          <div className="vtg-section-gap">
            <h2>User &amp; Corpus Overview (Aggregate Metadata)</h2>
            <div className="vtg-summary-grid">
              <div className="vtg-summary-card">
                <span className="vtg-summary-label">Total Users</span>
                <strong className="vtg-summary-value">{metrics.totalUsers}</strong>
              </div>
              <div className="vtg-summary-card">
                <span className="vtg-summary-label">Active Students</span>
                <strong className="vtg-summary-value">
                  {metrics.activeStudentsCount}
                </strong>
              </div>
              <div className="vtg-summary-card">
                <span className="vtg-summary-label">Active Faculty</span>
                <strong className="vtg-summary-value">
                  {metrics.activeFacultyCount}
                </strong>
              </div>
              <div className="vtg-summary-card">
                <span className="vtg-summary-label">
                  Pending Faculty Approvals
                </span>
                <strong className="vtg-summary-value">
                  {metrics.pendingFacultyApprovalsCount}
                </strong>
              </div>
              <div className="vtg-summary-card">
                <span className="vtg-summary-label">
                  Active Documents (Count Only)
                </span>
                <strong className="vtg-summary-value">
                  {metrics.activeDocumentsCount}
                </strong>
              </div>
              <div className="vtg-summary-card">
                <span className="vtg-summary-label">
                  Enabled / Total Corpus Entries
                </span>
                <strong className="vtg-summary-value">
                  {metrics.enabledCorpusEntriesCount} /{" "}
                  {metrics.totalCorpusEntriesCount}
                </strong>
              </div>
            </div>
          </div>

          {metrics.pendingFacultyApprovalsCount > 0 && (
            <div className="vtg-notice vtg-section-gap" role="status">
              <span>
                {metrics.pendingFacultyApprovalsCount} faculty{" "}
                {metrics.pendingFacultyApprovalsCount === 1
                  ? "account awaits"
                  : "accounts await"}{" "}
                approval.
              </span>{" "}
              <button
                type="button"
                className="vtg-btn-primary vtg-btn-sm"
                onClick={() => navigate("/admin/users")}
              >
                Review Pending Faculty
              </button>
            </div>
          )}

          <div className="vtg-section-gap">
            <h2>Processing Jobs by Status</h2>
            {jobStatusEntries.length === 0 ? (
              <p className="vtg-empty">
                No processing job counts have been recorded yet.
              </p>
            ) : (
              <div className="vtg-summary-grid">
                {JOB_STATUS_ORDER.map((statusKey) => (
                  <div key={statusKey} className="vtg-summary-card">
                    <span className="vtg-summary-label">{statusKey} Jobs</span>
                    <strong className="vtg-summary-value">
                      {metrics.jobsByStatus[statusKey] ?? 0}
                    </strong>
                  </div>
                ))}
              </div>
            )}
          </div>
        </>
      )}
    </section>
  );
}
