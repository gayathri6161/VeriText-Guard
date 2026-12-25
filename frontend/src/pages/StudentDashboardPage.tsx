import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { DocumentDetailsPanel } from "../components/DocumentDetailsPanel";
import { useAuth } from "../context/AuthContext";
import { fetchHistory, startAnalysis } from "../services/analysisService";
import { ApiClientError } from "../services/apiClient";
import {
  deleteDocument,
  getDocumentDetail,
  listActiveReviewers,
  listDocuments,
  shareWithReviewer
} from "../services/documentService";
import type { HistoryItem } from "../types/analysis";
import type { ReviewerOption } from "../types/auth";
import type { DocumentDetail, DocumentSummary } from "../types/document";
import { formatFileSize } from "../utils/fileValidation";

interface StudentDashboardPageProps {
  onNavigate?: (path: string) => void;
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

export function StudentDashboardPage({ onNavigate }: StudentDashboardPageProps) {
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

  const [historyItems, setHistoryItems] = useState<HistoryItem[]>([]);
  const [totalDocuments, setTotalDocuments] = useState<number>(0);
  const [documentSummaries, setDocumentSummaries] = useState<
    Record<string, DocumentSummary>
  >({});
  const [reviewers, setReviewers] = useState<ReviewerOption[]>([]);
  const [selectedReviewers, setSelectedReviewers] = useState<
    Record<string, string>
  >({});

  const [loading, setLoading] = useState<boolean>(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [busyDocumentId, setBusyDocumentId] = useState<string | null>(null);
  const [confirmDeleteDocId, setConfirmDeleteDocId] = useState<string | null>(
    null
  );

  const [detailDoc, setDetailDoc] = useState<DocumentDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState<boolean>(false);
  const [detailError, setDetailError] = useState<string | null>(null);

  const loadGenerationRef = useRef<number>(0);
  const actionLockRef = useRef<boolean>(false);

  const loadDashboard = useCallback(async () => {
    const gen = loadGenerationRef.current + 1;
    loadGenerationRef.current = gen;

    setLoading(true);
    setErrorMessage(null);

    try {
      const [historyRes, docsRes, reviewersRes] = await Promise.allSettled([
        fetchHistory({ page: 0, size: 20 }),
        listDocuments({ page: 0, size: 20 }),
        listActiveReviewers()
      ]);

      if (loadGenerationRef.current !== gen) {
        return;
      }

      if (historyRes.status === "rejected" && docsRes.status === "rejected") {
        const reason = historyRes.reason;
        setErrorMessage(
          reason instanceof ApiClientError
            ? reason.message
            : "Unable to load your student dashboard. Please try again."
        );
        setHistoryItems([]);
        setDocumentSummaries({});
        setTotalDocuments(0);
        setLoading(false);
        return;
      }

      const nextHistory =
        historyRes.status === "fulfilled" && Array.isArray(historyRes.value?.content)
          ? historyRes.value.content
          : [];
      const docsList =
        docsRes.status === "fulfilled" && Array.isArray(docsRes.value?.content)
          ? docsRes.value.content
          : [];

      const summaryMap: Record<string, DocumentSummary> = {};
      const initialReviewerSelection: Record<string, string> = {};
      for (const doc of docsList) {
        summaryMap[doc.documentId] = doc;
        initialReviewerSelection[doc.documentId] = doc.authorizedReviewerId ?? "";
      }
      for (const item of nextHistory) {
        if (!(item.documentId in initialReviewerSelection)) {
          initialReviewerSelection[item.documentId] =
            item.authorizedReviewerId ?? "";
        }
      }

      setHistoryItems(nextHistory);
      setDocumentSummaries(summaryMap);
      setSelectedReviewers(initialReviewerSelection);

      const reportedTotal =
        historyRes.status === "fulfilled" &&
        typeof historyRes.value?.totalElements === "number"
          ? historyRes.value.totalElements
          : docsRes.status === "fulfilled" &&
              typeof docsRes.value?.totalElements === "number"
            ? docsRes.value.totalElements
            : nextHistory.length;
      setTotalDocuments(reportedTotal);

      if (
        reviewersRes.status === "fulfilled" &&
        Array.isArray(reviewersRes.value)
      ) {
        setReviewers(reviewersRes.value);
      } else {
        setReviewers([]);
      }
    } catch (err) {
      if (loadGenerationRef.current !== gen) {
        return;
      }
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Unable to load your student dashboard. Please try again."
      );
    } finally {
      if (loadGenerationRef.current === gen) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
    return () => {
      loadGenerationRef.current += 1;
    };
  }, [loadDashboard]);

  const metrics = useMemo(() => {
    const completed = historyItems.filter(
      (item) => item.jobStatus === "COMPLETED"
    ).length;
    const activeJobs = historyItems.filter(
      (item) => item.jobStatus === "PENDING" || item.jobStatus === "PROCESSING"
    ).length;
    const shared = historyItems.filter(
      (item) => item.authorizedReviewerId !== null
    ).length;
    return { completed, activeJobs, shared };
  }, [historyItems]);

  const handleOpenDetails = async (documentId: string) => {
    setDetailLoading(true);
    setDetailError(null);
    setDetailDoc(null);

    try {
      const detail = await getDocumentDetail(documentId);
      setDetailDoc(detail);
    } catch (err) {
      setDetailError(
        err instanceof ApiClientError
          ? err.message
          : "Unable to load document details."
      );
    } finally {
      setDetailLoading(false);
    }
  };

  const handleShareUpdate = async (documentId: string) => {
    if (actionLockRef.current || busyDocumentId !== null) {
      return;
    }
    actionLockRef.current = true;
    setBusyDocumentId(documentId);
    setActionSuccess(null);
    setActionError(null);

    const reviewerId = selectedReviewers[documentId] || null;
    try {
      const updated = await shareWithReviewer(documentId, reviewerId);
      setHistoryItems((prev) =>
        prev.map((item) =>
          item.documentId === documentId
            ? { ...item, authorizedReviewerId: updated.authorizedReviewerId }
            : item
        )
      );
      setDocumentSummaries((prev) =>
        prev[documentId]
          ? {
              ...prev,
              [documentId]: {
                ...prev[documentId],
                authorizedReviewerId: updated.authorizedReviewerId
              }
            }
          : prev
      );
      setSelectedReviewers((prev) => ({
        ...prev,
        [documentId]: updated.authorizedReviewerId ?? ""
      }));
      if (detailDoc?.documentId === documentId) {
        setDetailDoc(updated);
      }
      setActionSuccess(
        updated.authorizedReviewerId
          ? `Shared "${updated.documentTitle}" with the selected faculty reviewer.`
          : `Revoked faculty reviewer access for "${updated.documentTitle}".`
      );
    } catch (err) {
      setActionError(
        err instanceof ApiClientError
          ? err.message
          : "Failed to update reviewer sharing. Please try again."
      );
    } finally {
      actionLockRef.current = false;
      setBusyDocumentId(null);
    }
  };

  const handleStartAnalysis = async (documentId: string) => {
    if (actionLockRef.current || busyDocumentId !== null) {
      return;
    }
    actionLockRef.current = true;
    setBusyDocumentId(documentId);
    setActionSuccess(null);
    setActionError(null);

    try {
      const job = await startAnalysis(documentId);
      navigate(`/jobs/${encodeURIComponent(job.jobId)}`);
    } catch (err) {
      setActionError(
        err instanceof ApiClientError
          ? err.message
          : "Unable to start analysis for this document."
      );
    } finally {
      actionLockRef.current = false;
      setBusyDocumentId(null);
    }
  };

  const handleDeleteDocument = async (documentId: string, title: string) => {
    if (actionLockRef.current || busyDocumentId !== null) {
      return;
    }
    actionLockRef.current = true;
    setBusyDocumentId(documentId);
    setActionSuccess(null);
    setActionError(null);

    try {
      await deleteDocument(documentId);
      setHistoryItems((prev) =>
        prev.filter((item) => item.documentId !== documentId)
      );
      setDocumentSummaries((prev) => {
        const next = { ...prev };
        delete next[documentId];
        return next;
      });
      setTotalDocuments((prev) => Math.max(0, prev - 1));
      setConfirmDeleteDocId(null);
      if (detailDoc?.documentId === documentId) {
        setDetailDoc(null);
      }
      setActionSuccess(`Deleted "${title}" and purged its extracted text.`);
    } catch (err) {
      setActionError(
        err instanceof ApiClientError
          ? err.message
          : "Failed to delete document. Please try again."
      );
    } finally {
      actionLockRef.current = false;
      setBusyDocumentId(null);
    }
  };

  return (
    <section
      className="vtg-card vtg-card-wide"
      aria-labelledby="student-heading"
    >
      <div className="vtg-report-header">
        <div>
          <h1 id="student-heading">Student Dashboard</h1>
          <p className="vtg-subtitle">
            Welcome, <strong>{user?.fullName}</strong> ({user?.email}). Manage
            your uploaded documents, monitor analysis status, and share reports
            with approved faculty reviewers.
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-primary"
            onClick={() => navigate("/upload")}
          >
            Upload Document
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() => navigate("/history")}
          >
            View History
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading}
            onClick={() => void loadDashboard()}
          >
            Refresh
          </button>
        </div>
      </div>

      <div className="vtg-summary-grid" aria-label="Student document summary">
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">Total Uploaded Documents</span>
          <strong className="vtg-summary-value">{totalDocuments}</strong>
        </div>
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">Completed Reports (Recent)</span>
          <strong className="vtg-summary-value">{metrics.completed}</strong>
        </div>
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">Active Jobs (Recent)</span>
          <strong className="vtg-summary-value">{metrics.activeJobs}</strong>
        </div>
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">Shared With Faculty (Recent)</span>
          <strong className="vtg-summary-value">{metrics.shared}</strong>
        </div>
      </div>

      {actionSuccess && (
        <div className="vtg-alert-success vtg-section-gap" role="status">
          {actionSuccess}
        </div>
      )}

      {actionError && (
        <div className="vtg-alert-error vtg-section-gap" role="alert">
          {actionError}
        </div>
      )}

      <DocumentDetailsPanel
        detail={detailDoc}
        loading={detailLoading}
        error={detailError}
        onClose={() => {
          setDetailDoc(null);
          setDetailError(null);
        }}
      />

      <div className="vtg-section-gap">
        <h2>My Recent Documents</h2>
        {loading ? (
          <div className="vtg-notice" role="status" aria-busy="true">
            Loading your student documents...
          </div>
        ) : errorMessage ? (
          <div className="vtg-alert-error" role="alert">
            <p className="vtg-alert-text">{errorMessage}</p>
            <div className="vtg-actions">
              <button
                type="button"
                className="vtg-btn-primary vtg-btn-sm"
                onClick={() => void loadDashboard()}
              >
                Retry
              </button>
            </div>
          </div>
        ) : historyItems.length === 0 ? (
          <div className="vtg-notice" role="status">
            <p className="vtg-alert-text">
              You have not uploaded any documents yet. Upload a TXT, PDF, or
              DOCX document to start plagiarism and AI-content assessment.
            </p>
            <div className="vtg-actions">
              <button
                type="button"
                className="vtg-btn-primary vtg-btn-sm"
                onClick={() => navigate("/upload")}
              >
                Upload Your First Document
              </button>
            </div>
          </div>
        ) : (
          <div className="vtg-table-wrap">
            <table className="vtg-table">
              <thead>
                <tr>
                  <th scope="col">Document</th>
                  <th scope="col">Uploaded & Status</th>
                  <th scope="col">Faculty Sharing</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {historyItems.map((item) => {
                  const summary = documentSummaries[item.documentId];
                  const statusValue = item.jobStatus ?? item.validationStatus;
                  const isBusy = busyDocumentId === item.documentId;
                  const currentSelection =
                    selectedReviewers[item.documentId] ?? "";
                  const currentSaved = item.authorizedReviewerId ?? "";
                  const sharingChanged = currentSelection !== currentSaved;

                  return (
                    <tr key={item.documentId}>
                      <td>
                        <div>
                          <strong>{item.documentTitle}</strong>{" "}
                          <span className="vtg-badge-light">
                            .{item.declaredExtension}
                          </span>
                        </div>
                        <div className="vtg-hint">
                          {summary?.originalFilename ?? item.documentId}
                          {summary
                            ? ` · ${formatFileSize(summary.fileSizeBytes)}`
                            : ""}
                          {summary?.wordCount !== null &&
                          summary?.wordCount !== undefined
                            ? ` · ${summary.wordCount} words`
                            : ""}
                        </div>
                        {item.courseOrContextTag && (
                          <div className="vtg-hint">{item.courseOrContextTag}</div>
                        )}
                      </td>
                      <td>
                        <div>
                          <span className={`vtg-status status-${statusValue}`}>
                            {statusValue}
                          </span>
                        </div>
                        <div className="vtg-hint">
                          {formatDateTime(item.uploadedAt)}
                        </div>
                        {item.overallSimilarityPct !== null && (
                          <div className="vtg-hint">
                            Similarity: {item.overallSimilarityPct}%
                            {item.aiLikelihoodScore !== null
                              ? ` · AI Heuristic: ${item.aiLikelihoodScore}`
                              : ""}
                          </div>
                        )}
                      </td>
                      <td>
                        <div className="vtg-share-control">
                          <select
                            aria-label={`Select faculty reviewer for ${item.documentTitle}`}
                            value={currentSelection}
                            disabled={isBusy}
                            onChange={(e) =>
                              setSelectedReviewers((prev) => ({
                                ...prev,
                                [item.documentId]: e.target.value
                              }))
                            }
                          >
                            <option value="">Private (Not Shared)</option>
                            {reviewers.map((rev) => (
                              <option key={rev.userId} value={rev.userId}>
                                {rev.fullName} ({rev.email})
                              </option>
                            ))}
                          </select>
                          <button
                            type="button"
                            className="vtg-btn-secondary vtg-btn-sm"
                            disabled={isBusy || !sharingChanged}
                            onClick={() => void handleShareUpdate(item.documentId)}
                          >
                            {isBusy ? "Saving..." : "Save Sharing"}
                          </button>
                        </div>
                      </td>
                      <td>
                        <div className="vtg-table-actions vtg-actions-wrap">
                          {item.reportId && item.jobStatus === "COMPLETED" ? (
                            <button
                              type="button"
                              className="vtg-btn-primary vtg-btn-sm"
                              onClick={() =>
                                navigate(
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
                                navigate(
                                  `/jobs/${encodeURIComponent(item.jobId!)}`
                                )
                              }
                            >
                              View Job Status
                            </button>
                          ) : (
                            <button
                              type="button"
                              className="vtg-btn-primary vtg-btn-sm"
                              disabled={isBusy}
                              onClick={() =>
                                void handleStartAnalysis(item.documentId)
                              }
                            >
                              Start Analysis
                            </button>
                          )}

                          <button
                            type="button"
                            className="vtg-btn-secondary vtg-btn-sm"
                            disabled={detailLoading}
                            onClick={() => void handleOpenDetails(item.documentId)}
                          >
                            Details
                          </button>

                          {confirmDeleteDocId === item.documentId ? (
                            <>
                              <button
                                type="button"
                                className="vtg-btn-danger vtg-btn-sm"
                                disabled={isBusy}
                                onClick={() =>
                                  void handleDeleteDocument(
                                    item.documentId,
                                    item.documentTitle
                                  )
                                }
                              >
                                {isBusy ? "Deleting..." : "Confirm Delete"}
                              </button>
                              <button
                                type="button"
                                className="vtg-btn-secondary vtg-btn-sm"
                                disabled={isBusy}
                                onClick={() => setConfirmDeleteDocId(null)}
                              >
                                Cancel
                              </button>
                            </>
                          ) : (
                            <button
                              type="button"
                              className="vtg-btn-danger vtg-btn-sm"
                              disabled={isBusy}
                              onClick={() =>
                                setConfirmDeleteDocId(item.documentId)
                              }
                            >
                              Delete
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
        )}
      </div>
    </section>
  );
}
