import { apiRequest, apiUploadFormData } from "./apiClient";
import type { PagedResponse, ReviewerOption } from "../types/auth";
import type {
  DocumentDetail,
  DocumentSummary,
  DocumentUploadResponse
} from "../types/document";

export interface DocumentListQuery {
  search?: string;
  page?: number;
  size?: number;
}

export interface UploadDocumentOptions {
  documentTitle?: string;
  courseOrContextTag?: string;
  onProgress?: (percent: number) => void;
}

export function uploadDocument(
  file: File,
  options: UploadDocumentOptions = {}
): Promise<DocumentUploadResponse> {
  const formData = new FormData();
  formData.append("file", file);
  if (options.documentTitle?.trim()) {
    formData.append("documentTitle", options.documentTitle.trim());
  }
  if (options.courseOrContextTag?.trim()) {
    formData.append("courseOrContextTag", options.courseOrContextTag.trim());
  }
  return apiUploadFormData<DocumentUploadResponse>(
    "/documents",
    formData,
    options.onProgress
  );
}

export function listDocuments(
  query: DocumentListQuery = {}
): Promise<PagedResponse<DocumentSummary>> {
  const params = new URLSearchParams();
  if (query.search) params.set("search", query.search);
  params.set("page", String(query.page ?? 0));
  params.set("size", String(query.size ?? 20));
  return apiRequest<PagedResponse<DocumentSummary>>(
    `/documents?${params.toString()}`
  );
}

export function getDocumentDetail(documentId: string): Promise<DocumentDetail> {
  return apiRequest<DocumentDetail>(`/documents/${documentId}`);
}

export function shareWithReviewer(
  documentId: string,
  reviewerUserId: string | null
): Promise<DocumentDetail> {
  return apiRequest<DocumentDetail>(`/documents/${documentId}/reviewer`, {
    method: "PATCH",
    body: JSON.stringify({ reviewerUserId })
  });
}

export function deleteDocument(documentId: string): Promise<void> {
  return apiRequest<void>(`/documents/${documentId}`, {
    method: "DELETE"
  });
}

export function listActiveReviewers(): Promise<ReviewerOption[]> {
  return apiRequest<ReviewerOption[]>("/reviewers");
}
