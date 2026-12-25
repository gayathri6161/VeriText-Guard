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

export interface BlobDownloadResult {
  blob: Blob;
  filename: string;
}

const MUTATING_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);
const AUTH_EXEMPT_401_PATHS = new Set([
  "/auth/me",
  "/auth/login",
  "/auth/register",
  "/auth/logout"
]);

let unauthorizedHandler: (() => void) | null = null;

export function registerUnauthorizedHandler(handler: (() => void) | null): void {
  unauthorizedHandler = handler;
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

async function ensureCsrfToken(): Promise<string | null> {
  let csrfToken = getCookieValue("XSRF-TOKEN");
  if (!csrfToken) {
    await fetch(`${API_BASE_URL}/health`, { credentials: "include" }).catch(
      () => undefined
    );
    csrfToken = getCookieValue("XSRF-TOKEN");
  }
  return csrfToken;
}

function notifyIfSessionExpired(path: string, status: number): void {
  const basePath = path.split("?")[0];
  if (status === 401 && !AUTH_EXEMPT_401_PATHS.has(basePath)) {
    unauthorizedHandler?.();
  }
}

export function parseApiError(
  status: number,
  statusText: string,
  responseText: string
): ApiClientError {
  if (responseText) {
    try {
      const parsed = JSON.parse(responseText) as unknown;
      if (
        parsed &&
        typeof parsed === "object" &&
        "errorCode" in parsed &&
        typeof (parsed as ApiErrorPayload).errorCode === "string"
      ) {
        return new ApiClientError(parsed as ApiErrorPayload);
      }
    } catch {
      // Fall through cleanly when response is plain text or HTML (e.g. proxy error)
    }
  }
  return new ApiClientError({
    status,
    errorCode: "ERR_HTTP_" + status,
    message: statusText || "Request failed"
  });
}

export function parseContentDispositionFilename(
  headerValue: string | null | undefined,
  fallbackFilename = "veritext-report.pdf"
): string {
  if (!headerValue) {
    return fallbackFilename;
  }

  let candidate: string | null = null;
  const utf8Match = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(headerValue);
  if (utf8Match?.[1]) {
    try {
      candidate = decodeURIComponent(utf8Match[1].trim());
    } catch {
      candidate = utf8Match[1].trim();
    }
  } else {
    const basicMatch = /filename\s*=\s*"([^"]+)"|filename\s*=\s*([^;\s]+)/i.exec(
      headerValue
    );
    candidate = (basicMatch?.[1] ?? basicMatch?.[2] ?? "").trim();
  }

  if (!candidate) {
    return fallbackFilename;
  }

  const sanitized = candidate
    .replace(/[/\\]/g, "_")
    .replace(/\.\./g, "")
    .replace(/[\u0000-\u001f\u007f<>:"|?*]/g, "")
    .trim();

  if (!sanitized || sanitized === "." || sanitized === "..") {
    return fallbackFilename;
  }
  return sanitized.slice(0, 200);
}

export async function apiRequest<T>(
  path: string,
  options: RequestInit = {}
): Promise<T> {
  const method = (options.method ?? "GET").toUpperCase();
  const headers = new Headers(options.headers ?? {});
  const isFormData =
    typeof FormData !== "undefined" && options.body instanceof FormData;

  if (options.body && !isFormData && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (isFormData) {
    headers.delete("Content-Type");
  }

  if (MUTATING_METHODS.has(method)) {
    const csrfToken = await ensureCsrfToken();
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

  if (!response.ok) {
    notifyIfSessionExpired(path, response.status);
    throw parseApiError(response.status, response.statusText, text);
  }

  if (!text || !text.trim()) {
    return undefined as T;
  }

  try {
    return JSON.parse(text) as T;
  } catch {
    throw new ApiClientError({
      status: response.status,
      errorCode: "ERR_INVALID_RESPONSE",
      message: "Server returned a non-JSON response."
    });
  }
}

export async function apiUploadFormData<T>(
  path: string,
  formData: FormData,
  onProgress?: (percent: number) => void
): Promise<T> {
  if (!onProgress || typeof XMLHttpRequest === "undefined") {
    return apiRequest<T>(path, {
      method: "POST",
      body: formData
    });
  }

  const csrfToken = await ensureCsrfToken();

  return new Promise<T>((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open("POST", `${API_BASE_URL}${path}`, true);
    xhr.withCredentials = true;
    if (csrfToken) {
      xhr.setRequestHeader("X-XSRF-TOKEN", csrfToken);
    }

    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && event.total > 0) {
        const pct = Math.min(100, Math.round((event.loaded / event.total) * 100));
        onProgress(pct);
      }
    };

    xhr.onload = () => {
      const responseText = xhr.responseText ?? "";
      if (xhr.status < 200 || xhr.status >= 300) {
        notifyIfSessionExpired(path, xhr.status);
        reject(parseApiError(xhr.status, xhr.statusText, responseText));
        return;
      }
      if (!responseText.trim()) {
        resolve(undefined as T);
        return;
      }
      try {
        resolve(JSON.parse(responseText) as T);
      } catch {
        reject(
          new ApiClientError({
            status: xhr.status,
            errorCode: "ERR_INVALID_RESPONSE",
            message: "Server returned a non-JSON response."
          })
        );
      }
    };

    xhr.onerror = () => {
      reject(
        new ApiClientError({
          status: 0,
          errorCode: "ERR_NETWORK",
          message: "Network error while uploading file."
        })
      );
    };

    xhr.send(formData);
  });
}

export async function apiDownloadBlob(
  path: string,
  fallbackFilename = "veritext-report.pdf"
): Promise<BlobDownloadResult> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: "GET",
    credentials: "include"
  });

  if (!response.ok) {
    const errorText = await response.text();
    notifyIfSessionExpired(path, response.status);
    throw parseApiError(response.status, response.statusText, errorText);
  }

  const blob = await response.blob();
  const disposition = response.headers?.get?.("Content-Disposition");
  const filename = parseContentDispositionFilename(disposition, fallbackFilename);
  return { blob, filename };
}
