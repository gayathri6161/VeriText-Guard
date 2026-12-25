import { useCallback, useEffect, useRef, useState } from "react";
import { fetchAdminJobs } from "../services/adminService";
import { ApiClientError } from "../services/apiClient";
import type { AdminJobItem } from "../types/admin";
import type { JobStatus } from "../types/analysis";
import { formatFileSize } from "../utils/fileValidation";

const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;

function formatDateTime(iso: string | null): string {
  if (!iso) {
    return "—";
  }
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return parsed.toLocaleString();
}

function isPotentiallyStale(job: AdminJobItem): boolean {
  if (job.jobStatus !== "PENDING" && job.jobStatus !== "PROCESSING") {
    return false;
  }
  const refIso = job.startedAt ?? job.createdAt;
  const refTime = Date.parse(refIso);
  if (Number.isNaN(refTime)) {
    return false;
  }
  return Date.now() - refTime > 15 * 60 * 1000;
}

export function AdminJobsPage() {
  const [jobs, setJobs] = useState<AdminJobItem[]>([]);
  const [statusFilter, setStatusFilter] = useState<"" | JobStatus>("");
  const [page, setPage] = useState<number>(0);
  const [size, setSize] = useState<number>(20);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(0);

  const [loading, setLoading] = useState<boolean>(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadGenerationRef = useRef<number>(0);

  const loadJobs = useCallback(async () => {
    const gen = loadGenerationRef.current + 1;
    loadGenerationRef.current = gen;
    setLoading(true);
    setErrorMessage(null);

    try {
      const response = await fetchAdminJobs({
        status: statusFilter || undefined,
        page,
        size
      });
      if (loadGenerationRef.current !== gen) {
        return;
      }
      const list = Array.isArray(response?.content) ? response.content : [];
      setJobs(list);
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
      setJobs([]);
      setTotalElements(0);
      setTotalPages(0);
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Failed to load processing jobs."
      );
    } finally {
      if (loadGenerationRef.current === gen) {
        setLoading(false);
      }
    }
  }, [statusFilter, page, size]);

  useEffect(() => {
    void loadJobs();
    return () => {
      loadGenerationRef.current += 1;
    };
  }, [loadJobs]);

  return (
    <section
      className="vtg-card vtg-card-wide"
      aria-labelledby="admin-jobs-heading"
    >
      <div className="vtg-report-header">
        <div>
          <h1 id="admin-jobs-heading">System Processing Jobs</h1>
          <p className="vtg-subtitle">
            Metadata-only operational view of asynchronous analysis jobs across
            the system. Document content and academic reports are excluded.
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading}
            onClick={() => void loadJobs()}
          >
            Refresh
          </button>
        </div>
      </div>

      <div className="vtg-notice" role="note">
        Stale pending or active jobs are automatically evaluated and marked
        failed by the backend recovery task. Manual job retry, cancel, or delete
        actions are not supported by the backend API.
      </div>

      <div className="vtg-filters vtg-section-gap">
        <label htmlFor="jobs-status-filter">
          Status
          <select
            id="jobs-status-filter"
            value={statusFilter}
            onChange={(e) => {
              setPage(0);
              setStatusFilter(e.target.value as "" | JobStatus);
            }}
          >
            <option value="">All Statuses</option>
            <option value="PENDING">PENDING</option>
            <option value="PROCESSING">PROCESSING</option>
            <option value="COMPLETED">COMPLETED</option>
            <option value="FAILED">FAILED</option>
          </select>
        </label>

        <label htmlFor="jobs-page-size">
          Page Size
          <select
            id="jobs-page-size"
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
              onClick={() => void loadJobs()}
            >
              Retry
            </button>
          </div>
        </div>
      )}

      {loading ? (
        <div className="vtg-notice" role="status" aria-busy="true">
          Loading processing jobs...
        </div>
      ) : jobs.length === 0 ? (
        <p className="vtg-empty">No processing jobs match the current filters.</p>
      ) : (
        <>
          <div className="vtg-table-wrap">
            <table className="vtg-table">
              <thead>
                <tr>
                  <th scope="col">Job &amp; Document IDs</th>
                  <th scope="col">File Metadata</th>
                  <th scope="col">Status &amp; Diagnostics</th>
                  <th scope="col">Timings</th>
                </tr>
              </thead>
              <tbody>
                {jobs.map((job) => {
                  const staleFlag = isPotentiallyStale(job);
                  return (
                    <tr key={job.jobId}>
                      <td>
                        <div>
                          Job: <code>{job.jobId}</code>
                        </div>
                        <div className="vtg-hint">
                          Doc: <code>{job.documentId}</code>
                        </div>
                        <div className="vtg-hint">
                          Initiated by: <code>{job.initiatedByUserId}</code>
                        </div>
                      </td>
                      <td>
                        <div>.{job.declaredExtension}</div>
                        <div className="vtg-hint">
                          {formatFileSize(job.fileSizeBytes)}
                        </div>
                      </td>
                      <td>
                        <div>
                          <span className={`vtg-status status-${job.jobStatus}`}>
                            {job.jobStatus}
                          </span>
                          {staleFlag && (
                            <span className="vtg-badge-shared">
                              Aged &gt; 15m
                            </span>
                          )}
                        </div>
                        {(job.failureCode || job.failureMessage) && (
                          <div className="vtg-hint">
                            {job.failureCode ? `${job.failureCode}: ` : ""}
                            {job.failureMessage ?? ""}
                          </div>
                        )}
                      </td>
                      <td>
                        <div>Created: {formatDateTime(job.createdAt)}</div>
                        <div className="vtg-hint">
                          Started: {formatDateTime(job.startedAt)}
                        </div>
                        <div className="vtg-hint">
                          Completed: {formatDateTime(job.completedAt)}
                          {job.durationMs !== null
                            ? ` (${job.durationMs} ms)`
                            : ""}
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
              total {totalElements === 1 ? "job" : "jobs"})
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
