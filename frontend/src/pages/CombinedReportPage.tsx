import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { useAuth } from "../context/AuthContext";
import { getDefaultHomeForRole } from "../routes";
import {
  downloadReportPdf,
  fetchReportFeedback,
  getCombinedReportById,
  submitReportFeedback
} from "../services/analysisService";
import { ApiClientError } from "../services/apiClient";
import type {
  CombinedReport,
  FeedbackCategory,
  FeedbackItem
} from "../types/analysis";

interface CombinedReportPageProps {
  reportId: string;
  onNavigate: (path: string) => void;
}

const MAX_FEEDBACK_COMMENT_LENGTH = 2000;

const FEEDBACK_CATEGORY_OPTIONS: Array<{
  value: FeedbackCategory;
  label: string;
}> = [
  { value: "HELPFUL", label: "Helpful assessment" },
  { value: "FALSE_POSITIVE_CONCERN", label: "False-positive concern" },
  { value: "CORPUS_GAP", label: "Missing reference corpus coverage" },
  { value: "HUMAN_REVIEW_NOTE", label: "Human review note" }
];

const FEEDBACK_CATEGORY_LABELS: Record<FeedbackCategory, string> = {
  HELPFUL: "Helpful",
  FALSE_POSITIVE_CONCERN: "False-Positive Concern",
  CORPUS_GAP: "Corpus Gap",
  HUMAN_REVIEW_NOTE: "Human Review Note"
};

const SIGNAL_KEY_LABELS: Record<string, string> = {
  assessmentBasis: "Assessment Basis",
  sentenceCount: "Sentence Count",
  wordCount: "Word Count",
  sentenceLengthVariance: "Sentence Length Variance",
  lexicalDiversity: "Lexical Diversity",
  ngramRepetitionIndex: "Trigram Repetition Index",
  punctuationUniformityIndex: "Punctuation Uniformity Index"
};

function formatTimestamp(iso: string | null | undefined): string {
  if (!iso) {
    return "—";
  }
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return parsed.toLocaleString();
}

function formatSignalLabel(key: string): string {
  if (SIGNAL_KEY_LABELS[key]) {
    return SIGNAL_KEY_LABELS[key];
  }
  return key
    .replace(/([a-z0-9])([A-Z])/g, "$1 $2")
    .replace(/_/g, " ")
    .replace(/^./, (c) => c.toUpperCase());
}

function formatSignalValue(value: unknown): string {
  if (value === null || value === undefined) {
    return "—";
  }
  if (typeof value === "number" || typeof value === "boolean") {
    return String(value);
  }
  if (typeof value === "string") {
    return value;
  }
  return JSON.stringify(value);
}

function triggerBrowserDownload(blob: Blob, filename: string): void {
  if (
    typeof URL === "undefined" ||
    typeof URL.createObjectURL !== "function"
  ) {
    return;
  }
  const objectUrl = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = objectUrl;
  anchor.download = filename;
  anchor.rel = "noopener";
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  if (typeof URL.revokeObjectURL === "function") {
    URL.revokeObjectURL(objectUrl);
  }
}

function clampPercentage(value: number | null | undefined): number {
  if (typeof value !== "number" || !Number.isFinite(value)) {
    return 0;
  }
  return Math.max(0, Math.min(100, value));
}

export function CombinedReportPage({
  reportId,
  onNavigate
}: CombinedReportPageProps) {
  const { user } = useAuth();
  const dashboardPath = user ? getDefaultHomeForRole(user.roleName) : "/";

  const [report, setReport] = useState<CombinedReport | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [loadError, setLoadError] = useState<{
    status: number;
    errorCode: string;
    message: string;
  } | null>(null);

  const [downloadingPdf, setDownloadingPdf] = useState<boolean>(false);
  const [downloadMessage, setDownloadMessage] = useState<string | null>(null);
  const [downloadError, setDownloadError] = useState<string | null>(null);

  const [feedbackItems, setFeedbackItems] = useState<FeedbackItem[]>([]);
  const [feedbackLoading, setFeedbackLoading] = useState<boolean>(false);
  const [feedbackLoadError, setFeedbackLoadError] = useState<string | null>(null);

  const [feedbackCategory, setFeedbackCategory] = useState<string>("");
  const [commentText, setCommentText] = useState<string>("");
  const [submittingFeedback, setSubmittingFeedback] = useState<boolean>(false);
  const [feedbackValidationError, setFeedbackValidationError] = useState<string | null>(
    null
  );
  const [feedbackSubmitError, setFeedbackSubmitError] = useState<string | null>(
    null
  );
  const [feedbackSuccessMessage, setFeedbackSuccessMessage] = useState<string | null>(
    null
  );

  const feedbackSubmittingLockRef = useRef<boolean>(false);
  const activeRequestIdRef = useRef<number>(0);

  const loadReportAndFeedback = useCallback(async () => {
    const reqId = activeRequestIdRef.current + 1;
    activeRequestIdRef.current = reqId;

    setLoading(true);
    setLoadError(null);
    setReport(null);
    setDownloadMessage(null);
    setDownloadError(null);
    setFeedbackItems([]);
    setFeedbackLoadError(null);

    try {
      const loadedReport = await getCombinedReportById(reportId);
      if (activeRequestIdRef.current !== reqId) {
        return;
      }
      setReport(loadedReport);
      setLoading(false);

      setFeedbackLoading(true);
      try {
        const items = await fetchReportFeedback(reportId);
        if (activeRequestIdRef.current !== reqId) {
          return;
        }
        setFeedbackItems(Array.isArray(items) ? items : []);
      } catch (fbErr) {
        if (activeRequestIdRef.current !== reqId) {
          return;
        }
        setFeedbackLoadError(
          fbErr instanceof ApiClientError
            ? fbErr.message
            : "Unable to load previously submitted feedback."
        );
      } finally {
        if (activeRequestIdRef.current === reqId) {
          setFeedbackLoading(false);
        }
      }
    } catch (err) {
      if (activeRequestIdRef.current !== reqId) {
        return;
      }
      setLoading(false);
      if (err instanceof ApiClientError) {
        setLoadError({
          status: err.status,
          errorCode: err.errorCode,
          message: err.message
        });
      } else {
        setLoadError({
          status: 0,
          errorCode: "ERR_NETWORK",
          message: "Unable to load the combined analysis report. Please try again."
        });
      }
    }
  }, [reportId]);

  useEffect(() => {
    void loadReportAndFeedback();
    return () => {
      activeRequestIdRef.current += 1;
    };
  }, [loadReportAndFeedback]);

  const handleDownloadPdf = async () => {
    if (!report || downloadingPdf) {
      return;
    }
    setDownloadingPdf(true);
    setDownloadMessage(null);
    setDownloadError(null);

    try {
      const { blob, filename } = await downloadReportPdf(report.reportId);
      triggerBrowserDownload(blob, filename);
      setDownloadMessage(`Downloaded ${filename}.`);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setDownloadError(err.message);
      } else {
        setDownloadError("Failed to download PDF report. Please try again.");
      }
    } finally {
      setDownloadingPdf(false);
    }
  };

  const handleFeedbackSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (feedbackSubmittingLockRef.current || submittingFeedback) {
      return;
    }

    setFeedbackValidationError(null);
    setFeedbackSubmitError(null);
    setFeedbackSuccessMessage(null);

    if (!feedbackCategory) {
      setFeedbackValidationError("Please select a feedback category.");
      return;
    }

    if (commentText.trim().length > MAX_FEEDBACK_COMMENT_LENGTH) {
      setFeedbackValidationError(
        `Feedback comments cannot exceed ${MAX_FEEDBACK_COMMENT_LENGTH} characters.`
      );
      return;
    }

    feedbackSubmittingLockRef.current = true;
    setSubmittingFeedback(true);

    try {
      const created = await submitReportFeedback(reportId, {
        feedbackCategory: feedbackCategory as FeedbackCategory,
        commentText: commentText.trim() || undefined
      });
      setFeedbackItems((prev) =>
        prev.some((item) => item.feedbackId === created.feedbackId)
          ? prev
          : [created, ...prev]
      );
      setFeedbackCategory("");
      setCommentText("");
      setFeedbackSuccessMessage("Feedback submitted and recorded on this report.");
    } catch (err) {
      if (err instanceof ApiClientError) {
        setFeedbackSubmitError(err.message);
      } else {
        setFeedbackSubmitError(
          "Unable to submit feedback due to a network error. Please try again."
        );
      }
    } finally {
      feedbackSubmittingLockRef.current = false;
      setSubmittingFeedback(false);
    }
  };

  if (loading) {
    return (
      <section
        className="vtg-card vtg-card-wide"
        aria-busy="true"
        aria-labelledby="report-loading-heading"
      >
        <h1 id="report-loading-heading">Combined Analysis Report</h1>
        <p className="vtg-subtitle">
          Loading combined report <code>{reportId}</code>...
        </p>
      </section>
    );
  }

  if (loadError) {
    const isForbidden = loadError.status === 403;
    const isNotFound = loadError.status === 404;

    return (
      <section
        className="vtg-card vtg-card-wide"
        role="alert"
        aria-labelledby="report-error-heading"
      >
        <h1 id="report-error-heading">
          {isForbidden
            ? "Access Denied"
            : isNotFound
              ? "Report Not Found"
              : "Unable to Load Combined Report"}
        </h1>
        <p className="vtg-subtitle">{loadError.message}</p>
        <p className="vtg-hint">
          Report ID: <code>{reportId}</code> ({loadError.errorCode})
        </p>
        <div className="vtg-actions">
          {!isForbidden && !isNotFound && (
            <button
              type="button"
              className="vtg-btn-primary"
              onClick={() => void loadReportAndFeedback()}
            >
              Retry
            </button>
          )}
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() => onNavigate("/history")}
          >
            Back to History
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

  if (!report) {
    return null;
  }

  const docInfo = report.documentInfo;
  const plagiarism = report.plagiarismAssessment;
  const ai = report.aiAssessment;
  const signalEntries = ai?.signalBreakdown
    ? Object.entries(ai.signalBreakdown)
    : [];

  return (
    <section
      className="vtg-card vtg-card-wide"
      aria-labelledby="combined-report-heading"
    >
      <div className="vtg-report-header">
        <div>
          <h1 id="combined-report-heading">Combined Analysis Report</h1>
          <p className="vtg-subtitle">
            {docInfo?.documentTitle ?? "Untitled Document"} (
            <code>{docInfo?.originalFilename ?? "Unknown filename"}</code>)
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-primary"
            disabled={downloadingPdf}
            onClick={() => void handleDownloadPdf()}
          >
            {downloadingPdf ? "Downloading PDF..." : "Download PDF Report"}
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() =>
              onNavigate(`/jobs/${encodeURIComponent(report.jobId)}`)
            }
          >
            View Job Status
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() => onNavigate("/history")}
          >
            Back to History
          </button>
        </div>
      </div>

      {downloadMessage && (
        <div className="vtg-alert-success" role="status">
          {downloadMessage}
        </div>
      )}

      {downloadError && (
        <div className="vtg-alert-error" role="alert">
          {downloadError}
        </div>
      )}

      <div className="vtg-notice" role="note">
        <strong>Human Review Required:</strong> {report.humanReviewNotice}
      </div>

      <dl className="vtg-detail-grid vtg-section-gap">
        <div className="vtg-detail-item">
          <dt>Report ID</dt>
          <dd>
            <code>{report.reportId}</code>
          </dd>
        </div>
        <div className="vtg-detail-item">
          <dt>Processing Status</dt>
          <dd>
            <span className={`vtg-status status-${report.processingStatus}`}>
              {report.processingStatus}
            </span>
          </dd>
        </div>
        <div className="vtg-detail-item">
          <dt>Report Generated</dt>
          <dd>{formatTimestamp(report.generatedAt)}</dd>
        </div>
        <div className="vtg-detail-item">
          <dt>Uploaded At</dt>
          <dd>{formatTimestamp(docInfo?.uploadedAt)}</dd>
        </div>
        <div className="vtg-detail-item">
          <dt>Word Count</dt>
          <dd>{docInfo?.wordCount ?? "—"}</dd>
        </div>
        <div className="vtg-detail-item">
          <dt>Context / Course Tag</dt>
          <dd>{docInfo?.courseOrContextTag ?? "—"}</dd>
        </div>
      </dl>

      <div className="vtg-report-sections">
        <article
          className="vtg-report-panel"
          aria-labelledby="plagiarism-section-heading"
        >
          <div className="vtg-panel-header">
            <div>
              <h2 id="plagiarism-section-heading">
                1. Corpus Plagiarism Similarity Assessment
              </h2>
              <p className="vtg-hint">
                Measures lexical overlap strictly against the configured reference
                corpus. Independent from AI stylometric indicators.
              </p>
            </div>
            {plagiarism && (
              <span className={`vtg-status band-${plagiarism.similarityBand}`}>
                {plagiarism.similarityBand}
              </span>
            )}
          </div>

          {plagiarism ? (
            <>
              <div className="vtg-score-row">
                <div>
                  <span className="vtg-score-value">
                    {plagiarism.overallSimilarityPct}%
                  </span>
                  <span className="vtg-score-label">
                    Overall corpus similarity ({plagiarism.corpusDocCount} corpus{" "}
                    {plagiarism.corpusDocCount === 1 ? "document" : "documents"}
                    )
                  </span>
                </div>
                <progress
                  className="vtg-progress-bar"
                  max={100}
                  value={clampPercentage(plagiarism.overallSimilarityPct)}
                  aria-label="Overall corpus similarity percentage"
                />
              </div>

              <p className="vtg-hint">
                {plagiarism.corpusScopeNotice} (Engine: {plagiarism.algorithmVersion})
              </p>

              <h3>Matched Corpus Sources</h3>
              {plagiarism.matches && plagiarism.matches.length > 0 ? (
                <ul className="vtg-match-list">
                  {plagiarism.matches.map((match) => (
                    <li key={match.matchId} className="vtg-match-card">
                      <div className="vtg-match-header">
                        <strong>{match.sourceTitle}</strong>
                        <span className="vtg-badge-light">
                          {match.externalDocCode} · {match.matchSimilarityPct}%
                          match
                        </span>
                      </div>
                      <p className="vtg-hint">
                        Document character offsets: {match.submittedStartOffset}–
                        {match.submittedEndOffset}
                      </p>
                      {match.matchedExcerpt && (
                        <blockquote className="vtg-excerpt">
                          {match.matchedExcerpt}
                        </blockquote>
                      )}
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="vtg-empty">
                  No matching passages were found in the available reference corpus.
                </p>
              )}
            </>
          ) : (
            <p className="vtg-empty">
              Plagiarism assessment details are not available for this report.
            </p>
          )}
        </article>

        <article
          className="vtg-report-panel"
          aria-labelledby="ai-section-heading"
        >
          <div className="vtg-panel-header">
            <div>
              <h2 id="ai-section-heading">
                2. AI-Content Stylometric Heuristic Assessment
              </h2>
              <p className="vtg-hint">
                Uncalibrated stylometric indicator — not a verified probability
                and not proof of AI or human authorship.
              </p>
            </div>
            {ai && (
              <span className={`vtg-status band-${ai.likelihoodBand}`}>
                {ai.likelihoodBand}
              </span>
            )}
          </div>

          {ai ? (
            <>
              <div className="vtg-score-row">
                <div>
                  <span className="vtg-score-value">
                    {ai.aiLikelihoodScore} / 100
                  </span>
                  <span className="vtg-score-label">
                    Heuristic stylometric indicator score (Model:{" "}
                    {ai.modelVersion})
                  </span>
                </div>
                <progress
                  className="vtg-progress-bar"
                  max={100}
                  value={clampPercentage(ai.aiLikelihoodScore)}
                  aria-label="Stylometric heuristic indicator score"
                />
              </div>

              <div className="vtg-notice" role="note">
                <strong>Limitation Notice:</strong> {ai.probabilisticDisclaimer}
              </div>

              <h3>Signal Breakdown</h3>
              {signalEntries.length > 0 ? (
                <dl className="vtg-signal-grid">
                  {signalEntries.map(([key, value]) => (
                    <div key={key} className="vtg-detail-item">
                      <dt>{formatSignalLabel(key)}</dt>
                      <dd>{formatSignalValue(value)}</dd>
                    </div>
                  ))}
                </dl>
              ) : (
                <p className="vtg-empty">
                  No stylometric signal breakdown details were recorded.
                </p>
              )}
            </>
          ) : (
            <p className="vtg-empty">
              AI-content heuristic assessment details are not available for this
              report.
            </p>
          )}
        </article>
      </div>

      <section
        className="vtg-report-panel vtg-section-gap"
        aria-labelledby="feedback-section-heading"
      >
        <h2 id="feedback-section-heading">Report Feedback & Review Notes</h2>
        <p className="vtg-hint">
          Record observations about corpus coverage, potential false positives, or
          human review context for this report.
        </p>

        {feedbackValidationError && (
          <div className="vtg-alert-error" role="alert">
            {feedbackValidationError}
          </div>
        )}

        {feedbackSubmitError && (
          <div className="vtg-alert-error" role="alert">
            {feedbackSubmitError}
          </div>
        )}

        {feedbackSuccessMessage && (
          <div className="vtg-alert-success" role="status">
            {feedbackSuccessMessage}
          </div>
        )}

        <form onSubmit={handleFeedbackSubmit} className="vtg-form" noValidate>
          <div className="vtg-field">
            <label htmlFor="feedback-category">Feedback Category</label>
            <select
              id="feedback-category"
              value={feedbackCategory}
              disabled={submittingFeedback}
              onChange={(e) => setFeedbackCategory(e.target.value)}
            >
              <option value="">Select a feedback category...</option>
              {FEEDBACK_CATEGORY_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          <div className="vtg-field">
            <label htmlFor="feedback-comment">Comment (optional)</label>
            <textarea
              id="feedback-comment"
              rows={3}
              value={commentText}
              maxLength={MAX_FEEDBACK_COMMENT_LENGTH}
              disabled={submittingFeedback}
              onChange={(e) => setCommentText(e.target.value)}
              placeholder="Provide context or notes for future review (up to 2,000 characters)"
            />
          </div>

          <div className="vtg-actions">
            <button
              type="submit"
              className="vtg-btn-primary"
              disabled={submittingFeedback}
            >
              {submittingFeedback ? "Submitting Feedback..." : "Submit Feedback"}
            </button>
          </div>
        </form>

        <div className="vtg-section-gap">
          <h3>Previously Submitted Feedback</h3>
          {feedbackLoading ? (
            <p className="vtg-hint">Loading feedback entries...</p>
          ) : feedbackLoadError ? (
            <div className="vtg-alert-error" role="alert">
              {feedbackLoadError}
            </div>
          ) : feedbackItems.length === 0 ? (
            <p className="vtg-empty">
              No feedback has been submitted for this report yet.
            </p>
          ) : (
            <ul className="vtg-feedback-list">
              {feedbackItems.map((item) => (
                <li key={item.feedbackId} className="vtg-feedback-card">
                  <div className="vtg-match-header">
                    <strong>{item.submittedByName}</strong>
                    <span className="vtg-badge-light">
                      {FEEDBACK_CATEGORY_LABELS[item.feedbackCategory] ??
                        item.feedbackCategory}
                    </span>
                  </div>
                  <p className="vtg-hint">{formatTimestamp(item.createdAt)}</p>
                  {item.commentText && (
                    <p className="vtg-feedback-body">{item.commentText}</p>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      </section>
    </section>
  );
}
