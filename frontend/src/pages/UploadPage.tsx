import {
  useRef,
  useState,
  type ChangeEvent,
  type DragEvent,
  type FormEvent,
  type KeyboardEvent
} from "react";
import { useAuth } from "../context/AuthContext";
import { getDefaultHomeForRole } from "../routes";
import { startAnalysis } from "../services/analysisService";
import { ApiClientError } from "../services/apiClient";
import { uploadDocument } from "../services/documentService";
import type { DocumentUploadResponse } from "../types/document";
import {
  ACCEPT_FILE_ATTRIBUTE,
  MAX_CONTEXT_TAG_LENGTH,
  MAX_DOCUMENT_TITLE_LENGTH,
  formatFileSize,
  validateUploadFile,
  validateUploadMetadata
} from "../utils/fileValidation";

interface UploadPageProps {
  onNavigate: (path: string) => void;
}

type SubmissionStage = "idle" | "uploading" | "starting_analysis";

export function UploadPage({ onNavigate }: UploadPageProps) {
  const { user } = useAuth();
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const submittingLockRef = useRef<boolean>(false);

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [documentTitle, setDocumentTitle] = useState<string>("");
  const [courseOrContextTag, setCourseOrContextTag] = useState<string>("");
  const [isDragging, setIsDragging] = useState<boolean>(false);
  const [stage, setStage] = useState<SubmissionStage>("idle");
  const [uploadProgress, setUploadProgress] = useState<number>(0);
  const [validationError, setValidationError] = useState<string | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);
  const [uploadedDoc, setUploadedDoc] = useState<DocumentUploadResponse | null>(null);
  const [duplicateDocId, setDuplicateDocId] = useState<string | null>(null);

  const isSubmitting = stage !== "idle";

  const applyFileSelection = (fileList: FileList | null) => {
    setServerError(null);
    setUploadedDoc(null);
    setDuplicateDocId(null);
    setUploadProgress(0);

    if (!fileList || fileList.length === 0) {
      return;
    }

    if (fileList.length > 1) {
      setSelectedFile(null);
      setValidationError("Please upload one document at a time.");
      return;
    }

    const file = fileList[0];
    const error = validateUploadFile(file);
    if (error) {
      setSelectedFile(null);
      setValidationError(error);
      return;
    }

    setValidationError(null);
    setSelectedFile(file);
  };

  const handleFileInputChange = (e: ChangeEvent<HTMLInputElement>) => {
    applyFileSelection(e.target.files);
    e.target.value = "";
  };

  const handleDragEnter = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    e.stopPropagation();
    if (!isSubmitting) {
      setIsDragging(true);
    }
  };

  const handleDragOver = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    e.stopPropagation();
    if (!isSubmitting && !isDragging) {
      setIsDragging(true);
    }
  };

  const handleDragLeave = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragging(false);
  };

  const handleDrop = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragging(false);
    if (isSubmitting) {
      return;
    }
    applyFileSelection(e.dataTransfer?.files ?? null);
  };

  const openFilePicker = () => {
    if (!isSubmitting) {
      fileInputRef.current?.click();
    }
  };

  const handleDropzoneKeyDown = (e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      openFilePicker();
    }
  };

  const handleRemoveFile = () => {
    if (isSubmitting) {
      return;
    }
    setSelectedFile(null);
    setValidationError(null);
    setServerError(null);
    setUploadedDoc(null);
    setDuplicateDocId(null);
    setUploadProgress(0);
  };

  const queueAnalysisForDocument = async (documentId: string) => {
    setStage("starting_analysis");
    const job = await startAnalysis(documentId);
    onNavigate(`/jobs/${encodeURIComponent(job.jobId)}`);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (submittingLockRef.current || isSubmitting) {
      return;
    }

    const fileError = validateUploadFile(selectedFile);
    if (fileError) {
      setValidationError(fileError);
      return;
    }

    const metadataError = validateUploadMetadata(documentTitle, courseOrContextTag);
    if (metadataError) {
      setValidationError(metadataError);
      return;
    }

    if (!selectedFile) {
      return;
    }

    submittingLockRef.current = true;
    setValidationError(null);
    setServerError(null);
    setDuplicateDocId(null);
    setUploadProgress(0);
    setStage("uploading");

    try {
      let targetDoc = uploadedDoc;
      if (!targetDoc) {
        targetDoc = await uploadDocument(selectedFile, {
          documentTitle,
          courseOrContextTag,
          onProgress: (pct) => setUploadProgress(pct)
        });
        setUploadProgress(100);
        setUploadedDoc(targetDoc);
      }

      await queueAnalysisForDocument(targetDoc.documentId);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerError(err.message);
        if (
          err.status === 409 &&
          err.errorCode === "ERR_DUPLICATE_UPLOAD" &&
          typeof err.details?.existingDocumentId === "string"
        ) {
          setDuplicateDocId(err.details.existingDocumentId);
        }
      } else {
        setServerError("Network error while communicating with the server. Please try again.");
      }
    } finally {
      submittingLockRef.current = false;
      setStage("idle");
    }
  };

  const handleAnalyzeDocumentId = async (targetDocumentId: string) => {
    if (submittingLockRef.current || isSubmitting) {
      return;
    }
    submittingLockRef.current = true;
    setServerError(null);

    try {
      await queueAnalysisForDocument(targetDocumentId);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerError(err.message);
      } else {
        setServerError("Network error while starting document analysis. Please try again.");
      }
    } finally {
      submittingLockRef.current = false;
      setStage("idle");
    }
  };

  return (
    <section className="vtg-card" aria-labelledby="upload-heading">
      <h1 id="upload-heading">Document Upload</h1>
      <p className="vtg-subtitle">
        Upload an academic document (.txt, .pdf, or .docx, max 10 MB) to extract
        text and initiate corpus plagiarism and stylometric AI-content analysis.
      </p>

      {validationError && (
        <div className="vtg-alert-error" role="alert">
          {validationError}
        </div>
      )}

      {serverError && (
        <div className="vtg-alert-error" role="alert">
          <p className="vtg-alert-text">{serverError}</p>
          {duplicateDocId && (
            <div className="vtg-actions">
              <button
                type="button"
                className="vtg-btn-secondary vtg-btn-sm"
                disabled={isSubmitting}
                onClick={() => void handleAnalyzeDocumentId(duplicateDocId)}
              >
                Analyze Existing Document
              </button>
            </div>
          )}
        </div>
      )}

      {uploadedDoc && serverError && (
        <div className="vtg-alert-success" role="status">
          <p className="vtg-alert-text">
            Uploaded <strong>{uploadedDoc.originalFilename}</strong> (
            {uploadedDoc.wordCount} extracted words). Text extraction succeeded,
            but analysis could not start yet.
          </p>
          <div className="vtg-actions">
            <button
              type="button"
              className="vtg-btn-primary vtg-btn-sm"
              disabled={isSubmitting}
              onClick={() => void handleAnalyzeDocumentId(uploadedDoc.documentId)}
            >
              Retry Analysis
            </button>
          </div>
        </div>
      )}

      <form onSubmit={handleSubmit} className="vtg-form" noValidate>
        <div className="vtg-field">
          <label htmlFor="upload-file-input">Document File</label>
          <input
            ref={fileInputRef}
            id="upload-file-input"
            type="file"
            accept={ACCEPT_FILE_ATTRIBUTE}
            onChange={handleFileInputChange}
            disabled={isSubmitting}
            className="vtg-visually-hidden"
          />

          <div
            role="button"
            tabIndex={isSubmitting ? -1 : 0}
            aria-label="Drag and drop a document here, or press Enter to browse"
            aria-describedby="upload-constraints-hint"
            className={`vtg-dropzone${isDragging ? " is-dragging" : ""}${
              isSubmitting ? " is-disabled" : ""
            }`}
            onClick={openFilePicker}
            onKeyDown={handleDropzoneKeyDown}
            onDragEnter={handleDragEnter}
            onDragOver={handleDragOver}
            onDragLeave={handleDragLeave}
            onDrop={handleDrop}
          >
            <p className="vtg-dropzone-title">
              Drag and drop your document here, or browse from your device
            </p>
            <p id="upload-constraints-hint" className="vtg-hint">
              Supported formats: TXT, text-based PDF, and DOCX. Maximum size: 10 MB.
              Empty files and scanned/image-only PDFs are not supported.
            </p>
            <div className="vtg-dropzone-actions">
              <button
                type="button"
                className="vtg-btn-secondary"
                disabled={isSubmitting}
                onClick={(e) => {
                  e.stopPropagation();
                  openFilePicker();
                }}
              >
                Browse File
              </button>
            </div>
          </div>
        </div>

        {selectedFile && (
          <div className="vtg-file-summary" aria-live="polite">
            <div className="vtg-file-meta">
              <span className="vtg-file-name">{selectedFile.name}</span>
              <span className="vtg-hint">
                {formatFileSize(selectedFile.size)}
                {selectedFile.type ? ` · ${selectedFile.type}` : ""}
              </span>
            </div>
            <div className="vtg-table-actions">
              <button
                type="button"
                className="vtg-btn-secondary vtg-btn-sm"
                disabled={isSubmitting}
                onClick={openFilePicker}
              >
                Replace File
              </button>
              <button
                type="button"
                className="vtg-btn-secondary vtg-btn-sm"
                disabled={isSubmitting}
                onClick={handleRemoveFile}
              >
                Remove File
              </button>
            </div>
          </div>
        )}

        <div className="vtg-field">
          <label htmlFor="document-title">Document Title (optional)</label>
          <input
            id="document-title"
            type="text"
            value={documentTitle}
            onChange={(e) => setDocumentTitle(e.target.value)}
            maxLength={MAX_DOCUMENT_TITLE_LENGTH}
            disabled={isSubmitting}
            placeholder="Defaults to uploaded filename if left blank"
          />
        </div>

        <div className="vtg-field">
          <label htmlFor="course-context-tag">
            Course or Context Tag (optional)
          </label>
          <input
            id="course-context-tag"
            type="text"
            value={courseOrContextTag}
            onChange={(e) => setCourseOrContextTag(e.target.value)}
            maxLength={MAX_CONTEXT_TAG_LENGTH}
            disabled={isSubmitting}
            placeholder="e.g., CS-401 Capstone Draft"
          />
        </div>

        {isSubmitting && (
          <div className="vtg-progress-panel" role="status" aria-live="polite">
            <div className="vtg-progress-header">
              <span>
                {stage === "uploading"
                  ? "Uploading document..."
                  : "Upload complete. Queuing analysis job..."}
              </span>
              <span>{uploadProgress}%</span>
            </div>
            <progress
              className="vtg-progress-bar"
              max={100}
              value={uploadProgress}
              aria-label="Upload progress"
            />
          </div>
        )}

        <div className="vtg-actions">
          <button
            type="submit"
            className="vtg-btn-primary"
            disabled={isSubmitting || !selectedFile || validationError !== null}
          >
            {stage === "uploading"
              ? "Uploading..."
              : stage === "starting_analysis"
                ? "Starting Analysis..."
                : "Upload & Start Analysis"}
          </button>
          {user && (
            <button
              type="button"
              className="vtg-btn-secondary"
              disabled={isSubmitting}
              onClick={() => onNavigate(getDefaultHomeForRole(user.roleName))}
            >
              Back to Dashboard
            </button>
          )}
        </div>
      </form>

      <div className="vtg-notice" role="note">
        Plagiarism checks compare against the configured reference corpus only.
        AI-content assessment uses an uncalibrated stylometric heuristic indicator
        and does not constitute proof of authorship. Human review is required for
        all academic decisions.
      </div>
    </section>
  );
}
