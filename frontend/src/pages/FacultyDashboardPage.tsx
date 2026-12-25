import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { DocumentDetailsPanel } from "../components/DocumentDetailsPanel";
import { useAuth } from "../context/AuthContext";
import { fetchHistory, startAnalysis } from "../services/analysisService";
import { ApiClientError } from "../services/apiClient";
import {
  deleteDocument,
  getDocumentDetail,
  listDocuments
} from "../services/documentService";
import type { HistoryItem } from "../types/analysis";
import type { DocumentDetail, DocumentSummary } from "../types/document";
import { formatFileSize } from "../utils/fileValidation";

interface FacultyDashboardPageProps {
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

export function FacultyDashboardPage({ onNavigate }: FacultyDashboardPageProps) {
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
  const [totalAccessible, setTotalAccessible] = useState<number>(0);
  const [documentSummaries, setDocumentSummaries] = useState<
    Record<string, DocumentSummary>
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
  const reviewQueueRef = useRef<HTMLDivElement | null>(null);

  const loadDashboard = useCallback(async () => {
    const gen = loadGenerationRef.current + 1;
    loadGenerationRef.current = gen;

    setLoading(true);
    setErrorMessage(null);

    try {
      const [historyRes, docsRes] = await Promise.allSettled([
        fetchHistory({ page: 0, size: 20 }),
        listDocuments({ page: 0, size: 20 })
      ]);

      if (loadGenerationRef.current !== gen) {
        return;
      }

      if (historyRes.status === "rejected" && docsRes.status === "rejected") {
        const reason = historyRes.reason;
        setErrorMessage(
          reason instanceof ApiClientError
            ? reason.message
            : "Unable to load your faculty dashboard. Please try again."
        );
        setHistoryItems([]);
        setDocumentSummaries({});
        setTotalAccessible(0);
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
      for (const doc of docsList) {
        summaryMap[doc.documentId] = doc;
      }

      setHistoryItems(nextHistory);
      setDocumentSummaries(summaryMap);

      const reportedTotal =
        historyRes.status === "fulfilled" &&
        typeof historyRes.value?.totalElements === "number"
          ? historyRes.value.totalElements
          : docsRes.status === "fulfilled" &&
              typeof docsRes.value?.totalElements === "number"
            ? docsRes.value.totalElements
            : nextHistory.length;
      setTotalAccessible(reportedTotal);
    } catch (err) {
      if (loadGenerationRef.current !== gen) {
        return;
      }
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Unable to load your faculty dashboard. Please try again."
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

  const { sharedReviewItems, ownItems, readySharedCount } = useMemo(() => {
    const shared = historyItems.filter((item) => item.sharedWithCurrentUser);
    const own = historyItems.filter((item) => !item.sharedWithCurrentUser);
    const ready = shared.filter(
      (item) => item.jobStatus === "COMPLETED" && item.reportId !== null
    ).length;
    return { sharedReviewItems: shared, ownItems: own, readySharedCount: ready };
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

  const handleDeleteOwnDocument = async (documentId: string, title: string) => {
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
      setTotalAccessible((prev) => Math.max(0, prev - 1));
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

  const handleOpenReviewQueue = () => {
    if (
      reviewQueueRef.current &&
      typeof reviewQueueRef.current.scrollIntoView === "function"
    ) {
      reviewQueueRef.current.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  };

  return (
    <section
      className="vtg-card vtg-card-wide"
      aria-labelledby="faculty-heading"
    >
      <div className="vtg-report-header">
        <div>
          <h1 id="faculty-heading">Faculty / Reviewer Dashboard</h1>
          <p className="vtg-subtitle">
            Signed in as approved reviewer <strong>{user?.fullName}</strong> (
            {user?.email}).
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
            onClick={handleOpenReviewQueue}
          >
            Review Queue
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

      <div className="vtg-notice" role="note">
        <strong>Review Scope Notice:</strong> You can inspect only your own
        uploaded documents and student submissions explicitly shared with you by
        their owners. You can record review notes as feedback on an opened
        combined report; formal academic approval or grading decisions occur
        outside this system.
      </div>

      <div className="vtg-summary-grid vtg-section-gap" aria-label="Faculty summary">
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">Total Accessible Documents</span>
          <strong className="vtg-summary-value">{totalAccessible}</strong>
        </div>
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">Shared Review Queue (Recent)</span>
          <strong className="vtg-summary-value">{sharedReviewItems.length}</strong>
        </div>
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">Shared Reports Ready (Recent)</span>
          <strong className="vtg-summary-value">{readySharedCount}</strong>
        </div>
        <div className="vtg-summary-card">
          <span className="vtg-summary-label">My Uploaded Documents (Recent)</span>
          <strong className="vtg-summary-value">{ownItems.length}</strong>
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

      {loading ? (
        <div className="vtg-notice vtg-section-gap" role="status" aria-busy="true">
          Loading faculty review queue and uploaded documents...
        </div>
      ) : errorMessage ? (
        <div className="vtg-alert-error vtg-section-gap" role="alert">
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
      ) : (
        <>
          <div
            ref={reviewQueueRef}
            className="vtg-section-gap"
            aria-labelledby="faculty-review-queue-heading"
          >
            <h2 id="faculty-review-queue-heading">
              Shared Documents Review Queue
            </h2>
            {sharedReviewItems.length === 0 ? (
              <div className="vtg-notice" role="status">
                No student documents have been explicitly shared with you for
                review yet.
              </div>
            ) : (
              <div className="vtg-table-wrap">
                <table className="vtg-table">
                  <thead>
                    <tr>
                      <th scope="col">Shared Document</th>
                      <th scope="col">Submitted & Status</th>
                      <th scope="col">Assessment Summary</th>
                      <th scope="col">Review Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {sharedReviewItems.map((item) => {
                      const summary = documentSummaries[item.documentId];
                      const statusValue =
                        item.jobStatus ?? item.validationStatus;

                      return (
                        <tr key={item.documentId}>
                          <td>
                            <div>
                              <strong>{item.documentTitle}</strong>{" "}
                              <span className="vtg-badge-light">
                                .{item.declaredExtension}
                              </span>
                              <span className="vtg-badge-shared">
                                Shared for review
                              </span>
                            </div>
                            <div className="vtg-hint">
                              {summary?.originalFilename ?? item.documentId}
                              {summary
                                ? ` · ${formatFileSize(summary.fileSizeBytes)}`
                                : ""}
                              {item.courseOrContextTag
                                ? ` · ${item.courseOrContextTag}`
                                : ""}
                            </div>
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
                          </td>
                          <td>
                            {item.overallSimilarityPct !== null ? (
                              <div>
                                <div>
                                  Similarity: <strong>{item.overallSimilarityPct}%</strong>
                                </div>
                                <div className="vtg-hint">
                                  AI Heuristic:{" "}
                                  {item.aiLikelihoodScore !== null
                                    ? `${item.aiLikelihoodScore} / 100`
                                    : "—"}
                                </div>
                              </div>
                            ) : (
                              "—"
                            )}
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
                                  Review Report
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
                                <span className="vtg-hint">Not yet analyzed</span>
                              )}
                              <button
                                type="button"
                                className="vtg-btn-secondary vtg-btn-sm"
                                disabled={detailLoading}
                                onClick={() =>
                                  void handleOpenDetails(item.documentId)
                                }
                              >
                                Details
                              </button>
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

          <div
            className="vtg-section-gap"
            aria-labelledby="faculty-own-docs-heading"
          >
            <h2 id="faculty-own-docs-heading">My Uploaded Documents</h2>
            {ownItems.length === 0 ? (
              <div className="vtg-notice" role="status">
                <p className="vtg-alert-text">
                  You have not uploaded any faculty documents yet.
                </p>
                <div className="vtg-actions">
                  <button
                    type="button"
                    className="vtg-btn-primary vtg-btn-sm"
                    onClick={() => navigate("/upload")}
                  >
                    Upload Document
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
                      <th scope="col">Assessment Summary</th>
                      <th scope="col">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {ownItems.map((item) => {
                      const summary = documentSummaries[item.documentId];
                      const statusValue =
                        item.jobStatus ?? item.validationStatus;
                      const isBusy = busyDocumentId === item.documentId;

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
                            </div>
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
                          </td>
                          <td>
                            {item.overallSimilarityPct !== null ? (
                              <div>
                                Similarity: <strong>{item.overallSimilarityPct}%</strong>
                                {item.aiLikelihoodScore !== null && (
                                  <div className="vtg-hint">
                                    AI Heuristic: {item.aiLikelihoodScore} / 100
                                  </div>
                                )}
                              </div>
                            ) : (
                              "—"
                            )}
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
                                onClick={() =>
                                  void handleOpenDetails(item.documentId)
                                }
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
                                      void handleDeleteOwnDocument(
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
        </>
      )}
    </section>
  );
}
