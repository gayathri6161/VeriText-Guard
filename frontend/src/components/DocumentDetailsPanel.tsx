import type { DocumentDetail } from "../types/document";
import { formatFileSize } from "../utils/fileValidation";

interface DocumentDetailsPanelProps {
  detail: DocumentDetail | null;
  loading: boolean;
  error: string | null;
  onClose: () => void;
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

export function DocumentDetailsPanel({
  detail,
  loading,
  error,
  onClose
}: DocumentDetailsPanelProps) {
  if (!loading && !error && !detail) {
    return null;
  }

  return (
    <section
      className="vtg-report-panel vtg-section-gap"
      aria-labelledby="doc-detail-heading"
    >
      <div className="vtg-panel-header">
        <div>
          <h2 id="doc-detail-heading">Document Details</h2>
          {detail && (
            <p className="vtg-hint">
              Metadata and text-extraction status for{" "}
              <strong>{detail.documentTitle}</strong>
            </p>
          )}
        </div>
        <button
          type="button"
          className="vtg-btn-secondary vtg-btn-sm"
          onClick={onClose}
        >
          Close Details
        </button>
      </div>

      {loading && (
        <p className="vtg-hint" role="status" aria-busy="true">
          Loading document details...
        </p>
      )}

      {error && (
        <div className="vtg-alert-error vtg-section-gap" role="alert">
          {error}
        </div>
      )}

      {detail && !loading && (
        <dl className="vtg-detail-grid vtg-section-gap">
          <div className="vtg-detail-item">
            <dt>Original Filename</dt>
            <dd>
              <code>{detail.originalFilename}</code>
            </dd>
          </div>
          <div className="vtg-detail-item">
            <dt>File Size & Type</dt>
            <dd>
              {formatFileSize(detail.fileSizeBytes)} · .{detail.declaredExtension} (
              {detail.detectedMimeType})
            </dd>
          </div>
          <div className="vtg-detail-item">
            <dt>Validation Status</dt>
            <dd>
              <span className={`vtg-status status-${detail.validationStatus}`}>
                {detail.validationStatus}
              </span>
            </dd>
          </div>
          <div className="vtg-detail-item">
            <dt>Extraction Status</dt>
            <dd>
              {detail.extractionStatus ?? "—"}
              {detail.extractionMethod ? ` (${detail.extractionMethod})` : ""}
            </dd>
          </div>
          <div className="vtg-detail-item">
            <dt>Word / Character Count</dt>
            <dd>
              {detail.wordCount ?? "—"} words / {detail.characterCount ?? "—"}{" "}
              chars
            </dd>
          </div>
          <div className="vtg-detail-item">
            <dt>Uploaded At</dt>
            <dd>{formatDateTime(detail.uploadedAt)}</dd>
          </div>
          <div className="vtg-detail-item">
            <dt>Retention Expires</dt>
            <dd>{formatDateTime(detail.retentionExpiresAt)}</dd>
          </div>
          <div className="vtg-detail-item">
            <dt>SHA-256 Checksum</dt>
            <dd>
              <code>{detail.sha256Checksum}</code>
            </dd>
          </div>
        </dl>
      )}
    </section>
  );
}
