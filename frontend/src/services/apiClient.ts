import { API_BASE_URL } from "../config/env";
import type { ApiErrorPayload } from "../types/auth";

export { API_BASE_URL };

export class ApiClientError extends Error {
  readonly status: number;
  readonly errorCode: string;
  readonly details?: Record<string, unknown>;

  constructor(payload: ApiErrorPayload) {
    super(payload.message || "Request failed");
    this.status = payload.status;
    this.errorCode = payload.errorCode || "ERR_UNKNOWN";
    this.details = payload.details;
  }
}

export function getCookieValue(name: string): string | null {
  if (typeof document === "undefined") {
    return null;
  }
  const cookies = document.cookie ? document.cookie.split("; ") : [];
  for (const entry of cookies) {
    const idx = entry.indexOf("=");
    if (idx > 0 && entry.slice(0, idx) === name) {
      return decodeURIComponent(entry.slice(idx + 1));
    }
  }
  return null;
}

const MUTATING_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);

export async function apiRequest<T>(
  path: string,
  options: RequestInit = {}
): Promise<T> {
  const method = (options.method ?? "GET").toUpperCase();
  const headers = new Headers(options.headers ?? {});

  if (options.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  if (MUTATING_METHODS.has(method)) {
    let csrfToken = getCookieValue("XSRF-TOKEN");
    if (!csrfToken) {
      await fetch(`${API_BASE_URL}/health`, { credentials: "include" }).catch(
        () => undefined
      );
      csrfToken = getCookieValue("XSRF-TOKEN");
    }
    if (csrfToken) {
      headers.set("X-XSRF-TOKEN", csrfToken);
    }
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    method,
    headers,
    credentials: "include"
  });

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  const parsed = text ? (JSON.parse(text) as unknown) : null;

  if (!response.ok) {
    const errPayload =
      parsed && typeof parsed === "object" && "errorCode" in parsed
        ? (parsed as ApiErrorPayload)
        : {
            status: response.status,
            errorCode: "ERR_HTTP_" + response.status,
            message: response.statusText || "Request failed"
          };
    throw new ApiClientError(errPayload);
  }

  return parsed as T;
}
