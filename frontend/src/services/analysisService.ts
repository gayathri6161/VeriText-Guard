import {
  apiDownloadBlob,
  apiRequest,
  type BlobDownloadResult
} from "./apiClient";
import type { PagedResponse } from "../types/auth";
import type {
  AiAssessmentResult,
  CombinedReport,
  CreateFeedbackRequest,
  FeedbackItem,
  HistoryItem,
  HistoryQuery,
  PlagiarismResult,
  ProcessingJob
} from "../types/analysis";

export function startAnalysis(documentId: string): Promise<ProcessingJob> {
  return apiRequest<ProcessingJob>(`/documents/${documentId}/analyze`, {
    method: "POST"
  });
}

export function getJobStatus(jobId: string): Promise<ProcessingJob> {
  return apiRequest<ProcessingJob>(`/jobs/${jobId}`);
}

export function getPlagiarismResult(jobId: string): Promise<PlagiarismResult> {
  return apiRequest<PlagiarismResult>(`/jobs/${jobId}/plagiarism-result`);
}

export function getAiResult(jobId: string): Promise<AiAssessmentResult> {
  return apiRequest<AiAssessmentResult>(`/jobs/${jobId}/ai-result`);
}

export function getCombinedReportByJobId(jobId: string): Promise<CombinedReport> {
  return apiRequest<CombinedReport>(`/jobs/${jobId}/report`);
}

export function getCombinedReportById(reportId: string): Promise<CombinedReport> {
  return apiRequest<CombinedReport>(`/reports/${reportId}`);
}

export function downloadReportPdf(reportId: string): Promise<BlobDownloadResult> {
  return apiDownloadBlob(
    `/reports/${reportId}/download`,
    `veritext-report-${reportId}.pdf`
  );
}

export function fetchHistory(
  query: HistoryQuery = {}
): Promise<PagedResponse<HistoryItem>> {
  const params = new URLSearchParams();
  if (query.status) params.set("status", query.status);
  if (query.search) params.set("search", query.search);
  if (query.fromDate) params.set("fromDate", query.fromDate);
  if (query.toDate) params.set("toDate", query.toDate);
  params.set("page", String(query.page ?? 0));
  params.set("size", String(query.size ?? 20));
  return apiRequest<PagedResponse<HistoryItem>>(`/history?${params.toString()}`);
}

export function fetchReportFeedback(reportId: string): Promise<FeedbackItem[]> {
  return apiRequest<FeedbackItem[]>(`/reports/${reportId}/feedback`);
}

export function submitReportFeedback(
  reportId: string,
  payload: CreateFeedbackRequest
): Promise<FeedbackItem> {
  return apiRequest<FeedbackItem>(`/reports/${reportId}/feedback`, {
    method: "POST",
    body: JSON.stringify(payload)
  });
}
