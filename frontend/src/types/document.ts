export type ValidationStatus =
  | "UPLOADED"
  | "VALIDATING"
  | "VALIDATED"
  | "VALIDATION_FAILED"
  | "DELETED";

export type ExtractionStatus =
  | "SUCCESS"
  | "FAILED_NO_TEXT"
  | "FAILED_CORRUPTED"
  | "FAILED_TOO_SHORT";

export interface DocumentUploadResponse {
  documentId: string;
  documentTitle: string;
  originalFilename: string;
  declaredExtension: string;
  fileSizeBytes: number;
  sha256Checksum: string;
  validationStatus: ValidationStatus;
  extractionStatus: ExtractionStatus;
  wordCount: number;
  uploadedAt: string;
}

export interface DocumentSummary {
  documentId: string;
  ownerUserId: string;
  authorizedReviewerId: string | null;
  documentTitle: string;
  courseOrContextTag: string | null;
  originalFilename: string;
  declaredExtension: string;
  fileSizeBytes: number;
  validationStatus: ValidationStatus;
  extractionStatus: ExtractionStatus | null;
  wordCount: number | null;
  uploadedAt: string;
}

export interface DocumentDetail {
  documentId: string;
  ownerUserId: string;
  authorizedReviewerId: string | null;
  documentTitle: string;
  courseOrContextTag: string | null;
  originalFilename: string;
  declaredExtension: string;
  detectedMimeType: string;
  fileSizeBytes: number;
  sha256Checksum: string;
  validationStatus: ValidationStatus;
  extractionStatus: ExtractionStatus | null;
  extractionMethod: string | null;
  wordCount: number | null;
  characterCount: number | null;
  retentionExpiresAt: string;
  uploadedAt: string;
  extractedAt: string | null;
}

export interface ShareReviewerRequest {
  reviewerUserId: string | null;
}
