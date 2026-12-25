import type { JobStatus } from "./analysis";

export type CorpusSourceType =
  | "PUBLIC_DOMAIN"
  | "OPEN_LICENSE"
  | "SYNTHETIC"
  | "EXPLICITLY_CONSENTED";

export interface AdminJobItem {
  jobId: string;
  documentId: string;
  initiatedByUserId: string;
  jobStatus: JobStatus;
  failureCode: string | null;
  failureMessage: string | null;
  declaredExtension: string;
  fileSizeBytes: number;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
  durationMs: number | null;
}

export interface AdminJobQuery {
  status?: JobStatus;
  page?: number;
  size?: number;
}

export interface CorpusEntry {
  corpusEntryId: string;
  externalDocCode: string;
  title: string;
  datasetCategory: string;
  sourceType: CorpusSourceType;
  licenseStatus: string;
  sourceUrlOrRef: string;
  enabled: boolean;
  addedByUserId: string | null;
  ingestedAt: string;
}

export interface CorpusQuery {
  sourceType?: CorpusSourceType;
  enabledOnly?: boolean;
  search?: string;
  page?: number;
  size?: number;
}

export interface CreateCorpusEntryRequest {
  externalDocCode: string;
  title: string;
  datasetCategory: string;
  sourceType: CorpusSourceType;
  licenseStatus: string;
  sourceUrlOrRef: string;
  indexedText: string;
  enabled?: boolean;
}

export interface UpdateCorpusEntryRequest {
  enabled: boolean;
}

export interface AdminConfig {
  maxUploadBytes: number;
  minWordCount: number;
  maxWordCount: number;
  retentionDays: number;
  orphanGraceMinutes: number;
  staleJobTimeoutMinutes: number;
  maxFilenameLength: number;
  multipartTransportMaxBytes: number;
  persistenceMode: string;
}

export interface UpdateAdminConfigRequest {
  maxUploadBytes: number;
  minWordCount: number;
  maxWordCount: number;
  retentionDays: number;
  orphanGraceMinutes: number;
  staleJobTimeoutMinutes: number;
}

export interface AdminMetrics {
  totalUsers: number;
  activeStudentsCount: number;
  activeFacultyCount: number;
  pendingFacultyApprovalsCount: number;
  activeDocumentsCount: number;
  totalCorpusEntriesCount: number;
  enabledCorpusEntriesCount: number;
  jobsByStatus: Record<string, number>;
}
