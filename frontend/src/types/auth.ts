export type RoleName = "ROLE_STUDENT" | "ROLE_FACULTY" | "ROLE_ADMIN";

export type AccountStatus =
  | "PENDING_APPROVAL"
  | "ACTIVE"
  | "REJECTED"
  | "DEACTIVATED";

export interface UserProfile {
  userId: string;
  email: string;
  fullName: string;
  roleName: RoleName;
  accountStatus: AccountStatus;
  createdAt: string;
}

export interface RegisterRequest {
  email: string;
  fullName: string;
  password: string;
  requestedRole: "ROLE_STUDENT" | "ROLE_FACULTY";
}

export interface RegisterResponse {
  userId: string;
  email: string;
  fullName: string;
  roleName: RoleName;
  accountStatus: AccountStatus;
  message: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AuditEventItem {
  auditEventId: string;
  occurredAt: string;
  actorUserId: string | null;
  actorRole: string;
  actionType: string;
  targetEntityType: string | null;
  targetEntityId: string | null;
  outcome: string;
  detailsSummary: string | null;
}

export interface ReviewerOption {
  userId: string;
  fullName: string;
  email: string;
}

export interface ApiErrorPayload {
  requestId?: string;
  timestamp?: string;
  status: number;
  errorCode: string;
  message: string;
  path?: string;
  details?: Record<string, unknown>;
}
