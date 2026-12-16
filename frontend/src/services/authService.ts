import { apiRequest } from "./apiClient";
import type {
  LoginRequest,
  RegisterRequest,
  RegisterResponse,
  UserProfile
} from "../types/auth";

export function registerUser(
  payload: RegisterRequest
): Promise<RegisterResponse> {
  return apiRequest<RegisterResponse>("/auth/register", {
    method: "POST",
    body: JSON.stringify(payload)
  });
}

export function loginUser(payload: LoginRequest): Promise<UserProfile> {
  return apiRequest<UserProfile>("/auth/login", {
    method: "POST",
    body: JSON.stringify(payload)
  });
}

export function logoutUser(): Promise<void> {
  return apiRequest<void>("/auth/logout", {
    method: "POST"
  });
}

export function fetchCurrentUser(): Promise<UserProfile> {
  return apiRequest<UserProfile>("/auth/me", {
    method: "GET"
  });
}
