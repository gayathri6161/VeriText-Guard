import { apiRequest } from "./apiClient";
import type {
  AccountStatus,
  AuditEventItem,
  PagedResponse,
  RoleName,
  UserProfile
} from "../types/auth";
import type {
  AdminConfig,
  AdminJobItem,
  AdminJobQuery,
  AdminMetrics,
  CorpusEntry,
  CorpusQuery,
  CreateCorpusEntryRequest,
  UpdateAdminConfigRequest
} from "../types/admin";

export interface AdminUserQuery {
  role?: string;
  status?: string;
  search?: string;
  page?: number;
  size?: number;
}

export interface AuditLogQuery {
  actionType?: string;
  outcome?: string;
  actorUserId?: string;
  fromDate?: string;
  toDate?: string;
  page?: number;
  size?: number;
}

export function fetchAdminUsers(
  query: AdminUserQuery = {}
): Promise<PagedResponse<UserProfile>> {
  const params = new URLSearchParams();
  if (query.role) params.set("role", query.role);
  if (query.status) params.set("status", query.status);
  if (query.search) params.set("search", query.search);
  params.set("page", String(query.page ?? 0));
  params.set("size", String(query.size ?? 20));
  return apiRequest<PagedResponse<UserProfile>>(
    `/admin/users?${params.toString()}`
  );
}

export function updateUserStatus(
  userId: string,
  accountStatus: AccountStatus,
  reason?: string
): Promise<UserProfile> {
  return apiRequest<UserProfile>(`/admin/users/${userId}/status`, {
    method: "PATCH",
    body: JSON.stringify({ accountStatus, reason })
  });
}

export function updateUserRole(
  userId: string,
  roleName: RoleName
): Promise<UserProfile> {
  return apiRequest<UserProfile>(`/admin/users/${userId}/role`, {
    method: "PATCH",
    body: JSON.stringify({ roleName })
  });
}

export function fetchAuditLogs(
  query: AuditLogQuery = {}
): Promise<PagedResponse<AuditEventItem>> {
  const params = new URLSearchParams();
  if (query.actionType) params.set("actionType", query.actionType);
  if (query.outcome) params.set("outcome", query.outcome);
  if (query.actorUserId) params.set("actorUserId", query.actorUserId);
  if (query.fromDate) params.set("fromDate", query.fromDate);
  if (query.toDate) params.set("toDate", query.toDate);
  params.set("page", String(query.page ?? 0));
  params.set("size", String(query.size ?? 20));
  return apiRequest<PagedResponse<AuditEventItem>>(
    `/admin/audit-logs?${params.toString()}`
  );
}

export function fetchAdminJobs(
  query: AdminJobQuery = {}
): Promise<PagedResponse<AdminJobItem>> {
  const params = new URLSearchParams();
  if (query.status) params.set("status", query.status);
  params.set("page", String(query.page ?? 0));
  params.set("size", String(query.size ?? 20));
  return apiRequest<PagedResponse<AdminJobItem>>(
    `/admin/jobs?${params.toString()}`
  );
}

export function fetchCorpusEntries(
  query: CorpusQuery = {}
): Promise<PagedResponse<CorpusEntry>> {
  const params = new URLSearchParams();
  if (query.sourceType) params.set("sourceType", query.sourceType);
  if (typeof query.enabledOnly === "boolean") {
    params.set("enabledOnly", String(query.enabledOnly));
  }
  if (query.search) params.set("search", query.search);
  params.set("page", String(query.page ?? 0));
  params.set("size", String(query.size ?? 20));
  return apiRequest<PagedResponse<CorpusEntry>>(
    `/admin/corpus?${params.toString()}`
  );
}

export function createCorpusEntry(
  payload: CreateCorpusEntryRequest
): Promise<CorpusEntry> {
  return apiRequest<CorpusEntry>("/admin/corpus", {
    method: "POST",
    body: JSON.stringify(payload)
  });
}

export function updateCorpusEntryStatus(
  corpusEntryId: string,
  enabled: boolean
): Promise<CorpusEntry> {
  return apiRequest<CorpusEntry>(`/admin/corpus/${corpusEntryId}`, {
    method: "PATCH",
    body: JSON.stringify({ enabled })
  });
}

export function fetchAdminConfig(): Promise<AdminConfig> {
  return apiRequest<AdminConfig>("/admin/config");
}

export function updateAdminConfig(
  payload: UpdateAdminConfigRequest
): Promise<AdminConfig> {
  return apiRequest<AdminConfig>("/admin/config", {
    method: "PUT",
    body: JSON.stringify(payload)
  });
}

export function fetchAdminMetrics(): Promise<AdminMetrics> {
  return apiRequest<AdminMetrics>("/admin/metrics");
}
