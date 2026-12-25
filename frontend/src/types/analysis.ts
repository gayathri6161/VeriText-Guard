import type { ValidationStatus } from "./document";

export type JobStatus = "PENDING" | "PROCESSING" | "COMPLETED" | "FAILED";

export type SimilarityBand =
  | "NONE_DETECTED"
  | "LOW_SIMILARITY"
  | "MODERATE_SIMILARITY"
  | "HIGH_SIMILARITY";

export type LikelihoodBand =
  | "LOW_LIKELIHOOD"
  | "MODERATE_LIKELIHOOD"
  | "ELEVATED_LIKELIHOOD";

export type ReportFormat = "PDF" | "HTML" | "JSON";

export type FeedbackCategory =
  | "HELPFUL"
  | "FALSE_POSITIVE_CONCERN"
  | "CORPUS_GAP"
  | "HUMAN_REVIEW_NOTE";

export interface ProcessingJob {
  jobId: string;
  documentId: string;
  jobStatus: JobStatus;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
  durationMs: number | null;
  failureCode: string | null;
  failureMessage: string | null;
  reportId: string | null;
}

export interface PlagiarismMatch {
  matchId: string;
  externalDocCode: string;
  sourceTitle: string;
  matchSimilarityPct: number;
  submittedStartOffset: number;
  submittedEndOffset: number;
  matchedExcerpt: string;
}

export interface PlagiarismResult {
  plagiarismResultId: string;
  jobId: string;
  overallSimilarityPct: number;
  similarityBand: SimilarityBand;
  corpusDocCount: number;
  corpusScopeNotice: string;
  algorithmVersion: string;
  matches: PlagiarismMatch[];
}

export interface AiAssessmentResult {
  aiResultId: string;
  jobId: string;
  aiLikelihoodScore: number;
  likelihoodBand: LikelihoodBand;
  signalBreakdown: Record<string, unknown>;
  probabilisticDisclaimer: string;
  modelVersion: string;
}

export interface CombinedReportDocumentInfo {
  documentId: string;
  documentTitle: string;
  courseOrContextTag: string | null;
  originalFilename: string;
  declaredExtension: string;
  wordCount: number | null;
  characterCount: number | null;
  sha256Checksum: string;
  uploadedAt: string;
}

export interface CombinedReport {
  reportId: string;
  jobId: string;
  processingStatus: JobStatus;
  durationMs: number | null;
  generatedAt: string;
  reportFormat: ReportFormat;
  humanReviewNotice: string;
  documentInfo: CombinedReportDocumentInfo;
  plagiarismAssessment: PlagiarismResult;
  aiAssessment: AiAssessmentResult;
}

export interface HistoryItem {
  documentId: string;
  ownerUserId: string;
  authorizedReviewerId: string | null;
  sharedWithCurrentUser: boolean;
  jobId: string | null;
  reportId: string | null;
  documentTitle: string;
  courseOrContextTag: string | null;
  declaredExtension: string;
  validationStatus: ValidationStatus;
  jobStatus: JobStatus | null;
  overallSimilarityPct: number | null;
  similarityBand: SimilarityBand | null;
  aiLikelihoodScore: number | null;
  likelihoodBand: LikelihoodBand | null;
  uploadedAt: string;
  analyzedAt: string | null;
}

export interface HistoryQuery {
  status?: JobStatus;
  search?: string;
  fromDate?: string;
  toDate?: string;
  page?: number;
  size?: number;
}

export interface CreateFeedbackRequest {
  feedbackCategory: FeedbackCategory;
  commentText?: string;
}

export interface FeedbackItem {
  feedbackId: string;
  reportId: string;
  submittedByUserId: string;
  submittedByName: string;
  feedbackCategory: FeedbackCategory;
  commentText: string | null;
  createdAt: string;
}
