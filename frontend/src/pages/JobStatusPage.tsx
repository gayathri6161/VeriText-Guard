import { useAuth } from "../context/AuthContext";
import { useJobPolling } from "../hooks/useJobPolling";
import { getDefaultHomeForRole } from "../routes";
import type { JobStatus } from "../types/analysis";

interface JobStatusPageProps {
  jobId: string;
  onNavigate: (path: string) => void;
}

function formatTimestamp(iso: string | null): string {
  if (!iso) {
    return "—";
  }
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return parsed.toLocaleString();
}

function getStatusExplanation(status: JobStatus): string {
  switch (status) {
    case "PENDING":
      return "Your document is queued for processing. This page checks for status updates automatically every 3 seconds.";
    case "PROCESSING":
      return "VeriText Guard is comparing extracted text against the available reference corpus and evaluating stylometric indicators. Detailed percentage progress is not emitted by the backend until processing finishes.";
    case "COMPLETED":
      return "Analysis finished successfully. Your combined report is ready to inspect.";
    case "FAILED":
      return "This processing job could not be completed. Review the recorded error details below.";
  }
}

export function JobStatusPage({ jobId, onNavigate }: JobStatusPageProps) {
  const { user } = useAuth();
  const {
    job,
    documentDetail,
    loading,
    fatalError,
    pollingWarning,
    isPolling,
    isTabHidden,
    refreshNow
  } = useJobPolling(jobId);

  const dashboardPath = user ? getDefaultHomeForRole(user.roleName) : "/";

  if (fatalError) {
    const isForbidden = fatalError.status === 403;
    const isNotFound = fatalError.status === 404;

    return (
      <section className="vtg-card" role="alert" aria-labelledby="job-error-heading">
        <h1 id="job-error-heading">
          {isForbidden
            ? "Access Denied"
            : isNotFound
              ? "Processing Job Not Found"
              : "Unable to Load Processing Job"}
        </h1>
        <p className="vtg-subtitle">{fatalError.message}</p>
        <p className="vtg-hint">
          Job ID: <code>{jobId}</code> ({fatalError.errorCode})
        </p>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-primary"
            onClick={() => onNavigate("/upload")}
          >
            Go to Document Upload
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() => onNavigate(dashboardPath)}
          >
            Back to Dashboard
          </button>
        </div>
      </section>
    );
  }

  if (loading && !job) {
    return (
      <section className="vtg-card" aria-busy="true" aria-labelledby="job-loading-heading">
        <h1 id="job-loading-heading">Processing Status</h1>
        <p className="vtg-subtitle">
          Loading status for job <code>{jobId}</code>...
        </p>
      </section>
    );
  }

  return (
    <section className="vtg-card" aria-labelledby="job-status-heading">
      <h1 id="job-status-heading">Processing Status</h1>
      <p className="vtg-subtitle">
        Track the asynchronous analysis lifecycle for your submitted document.
      </p>

      {pollingWarning && (
        <div className="vtg-alert-error" role="status">
          {pollingWarning}
        </div>
      )}

      {job && (
        <>
          <dl className="vtg-detail-grid">
            <div className="vtg-detail-item">
              <dt>Current Status</dt>
              <dd>
                <span className={`vtg-status status-${job.jobStatus}`}>
                  {job.jobStatus}
                </span>
              </dd>
            </div>

            <div className="vtg-detail-item">
              <dt>Document Filename</dt>
              <dd>
                {documentDetail ? (
                  <>
                    <strong>{documentDetail.originalFilename}</strong>
                    {documentDetail.documentTitle &&
                    documentDetail.documentTitle !== documentDetail.originalFilename
                      ? ` (${documentDetail.documentTitle})`
                      : ""}
                  </>
                ) : (
                  <span className="vtg-hint">
                    Document ID: <code>{job.documentId}</code>
                  </span>
                )}
              </dd>
            </div>

            <div className="vtg-detail-item">
              <dt>Job ID</dt>
              <dd>
                <code>{job.jobId}</code>
              </dd>
            </div>

            <div className="vtg-detail-item">
              <dt>Submitted At</dt>
              <dd>{formatTimestamp(job.createdAt)}</dd>
            </div>

            {job.startedAt && (
              <div className="vtg-detail-item">
                <dt>Processing Started</dt>
                <dd>{formatTimestamp(job.startedAt)}</dd>
              </div>
            )}

            {job.completedAt && (
              <div className="vtg-detail-item">
                <dt>Completed At</dt>
                <dd>{formatTimestamp(job.completedAt)}</dd>
              </div>
            )}

            {job.durationMs !== null && (
              <div className="vtg-detail-item">
                <dt>Duration</dt>
                <dd>{job.durationMs} ms</dd>
              </div>
            )}
          </dl>

          <div className="vtg-notice" role="status">
            <p className="vtg-alert-text">{getStatusExplanation(job.jobStatus)}</p>
            {isPolling && isTabHidden && (
              <p className="vtg-hint">
                Automatic updates are paused while this browser tab is hidden.
              </p>
            )}
          </div>

          {job.jobStatus === "FAILED" && (
            <div className="vtg-alert-error vtg-section-gap" role="alert">
              <p className="vtg-alert-text">
                <strong>Failure details:</strong>{" "}
                {job.failureMessage ?? "The analysis job could not be completed."}
                {job.failureCode ? ` (${job.failureCode})` : ""}
              </p>
              <p className="vtg-hint">
                Retry guidance: Automatic job retry is not enabled for failed jobs.
                Verify that your document contains readable text, check whether an
                active reference corpus is configured, or upload a revised document
                to start a new analysis.
              </p>
            </div>
          )}

          <div className="vtg-actions vtg-section-gap">
            {job.jobStatus === "COMPLETED" && job.reportId && (
              <button
                type="button"
                className="vtg-btn-primary"
                onClick={() =>
                  onNavigate(`/reports/${encodeURIComponent(job.reportId!)}`)
                }
              >
                View Combined Report
              </button>
            )}

            {isPolling && (
              <button
                type="button"
                className="vtg-btn-secondary"
                onClick={refreshNow}
              >
                Refresh Status
              </button>
            )}

            <button
              type="button"
              className="vtg-btn-secondary"
              onClick={() => onNavigate("/upload")}
            >
              Upload Another Document
            </button>

            <button
              type="button"
              className="vtg-btn-secondary"
              onClick={() => onNavigate(dashboardPath)}
            >
              Back to Dashboard
            </button>
          </div>
        </>
      )}
    </section>
  );
}
