import { apiRequest } from "./apiClient";
import type {
  AccountStatus,
  AuditEventItem,
  PagedResponse,
  RoleName,
  UserProfile
} from "../types/auth";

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
  params.set("page", String(query.page ?? 0));
  params.set("size", String(query.size ?? 20));
  return apiRequest<PagedResponse<AuditEventItem>>(
    `/admin/audit-logs?${params.toString()}`
  );
}
