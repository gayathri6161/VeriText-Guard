import { expect, type Page } from "@playwright/test";

function readEnv(name: string): string {
  const proc = (
    globalThis as unknown as {
      process?: { env?: Record<string, string | undefined> };
    }
  ).process;
  return proc?.env?.[name]?.trim() ?? "";
}

export const API_BASE_URL =
  readEnv("PLAYWRIGHT_API_BASE_URL") ||
  readEnv("VITE_API_BASE_URL") ||
  "http://localhost:8080/api/v1";

export function getAdminCredentials(): {
  email: string;
  password: string;
} | null {
  const email = readEnv("E2E_ADMIN_EMAIL") || readEnv("BOOTSTRAP_ADMIN_EMAIL");
  const password =
    readEnv("E2E_ADMIN_PASSWORD") || readEnv("BOOTSTRAP_ADMIN_PASSWORD");
  if (!email || !password) {
    return null;
  }
  return { email, password };
}

export function generateEphemeralPassword(): string {
  const bytes = new Uint8Array(8);
  globalThis.crypto.getRandomValues(bytes);
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join(
    ""
  );
  return `VtgE2E!${hex}9A`;
}

export function encodeFilePayload(
  name: string,
  mimeType: string,
  content: string
): { name: string; mimeType: string; buffer: never } {
  const bytes = new TextEncoder().encode(content);
  const BufferCtor = (
    globalThis as unknown as {
      Buffer: { from: (arr: Uint8Array) => never };
    }
  ).Buffer;
  return {
    name,
    mimeType,
    buffer: BufferCtor.from(bytes)
  };
}

export function buildControlledSampleText(seedTag: string): string {
  return [
    `VeriText Guard automated verification document (${seedTag}).`,
    "Academic integrity verification combines corpus-bounded textual similarity analysis",
    "with transparent stylometric indicators designed strictly to support human review.",
    "Students submit drafts in plain text, PDF, or OOXML formats through validated channels,",
    "and faculty reviewers inspect only documents explicitly shared with their accounts.",
    "Heuristic stylometric scores fluctuate across technical prose, concise summaries,",
    "and multilingual writing, so automated scores never serve as definitive proof of authorship.",
    "Every consequential academic evaluation requires careful contextual examination by qualified reviewers."
  ].join(" ");
}

export interface TelemetryMonitor {
  unexpectedConsoleErrors: string[];
  unexpectedPageErrors: string[];
  serverErrorResponses: string[];
  reset: () => void;
  assertClean: () => void;
}

export function attachBrowserTelemetry(
  page: Page,
  allowedErrorStatuses: number[] = []
): TelemetryMonitor {
  const allowedStatuses = new Set(allowedErrorStatuses);
  const monitor: TelemetryMonitor = {
    unexpectedConsoleErrors: [],
    unexpectedPageErrors: [],
    serverErrorResponses: [],
    reset() {
      this.unexpectedConsoleErrors = [];
      this.unexpectedPageErrors = [];
      this.serverErrorResponses = [];
    },
    assertClean() {
      expect(this.unexpectedPageErrors).toEqual([]);
      expect(this.serverErrorResponses).toEqual([]);
      expect(this.unexpectedConsoleErrors).toEqual([]);
    }
  };

  page.on("pageerror", (err) => {
    monitor.unexpectedPageErrors.push(err.message);
  });

  page.on("console", (msg) => {
    if (msg.type() === "error") {
      const text = msg.text();
      if (
        allowedStatuses.size > 0 &&
        /status of (401|403|404|409|422)/i.test(text)
      ) {
        return;
      }
      monitor.unexpectedConsoleErrors.push(text);
    }
  });

  page.on("response", (res) => {
    const status = res.status();
    if (status >= 500) {
      monitor.serverErrorResponses.push(`${status} ${res.url()}`);
    } else if (
      status >= 400 &&
      !allowedStatuses.has(status) &&
      !(status === 401 && res.url().endsWith("/auth/me"))
    ) {
      monitor.serverErrorResponses.push(`${status} ${res.url()}`);
    }
  });

  return monitor;
}

export async function registerUserViaUi(
  page: Page,
  params: {
    fullName: string;
    email: string;
    password: string;
    role: "ROLE_STUDENT" | "ROLE_FACULTY";
  }
): Promise<void> {
  await page.goto("/register");
  await expect(
    page.getByRole("heading", { name: /Create Your VeriText Guard Account/i })
  ).toBeVisible();

  await page.getByLabel(/Full Name/i).fill(params.fullName);
  await page.getByLabel(/Email Address/i).fill(params.email);
  await page.getByLabel(/^Password$/i).fill(params.password);
  await page.locator(`input[value="${params.role}"]`).check();
  await page.getByRole("button", { name: /Create Account/i }).click();

  await expect(page.getByRole("status")).toBeVisible();
}

export async function loginViaUi(
  page: Page,
  email: string,
  password: string
): Promise<void> {
  await page.goto("/login");
  await expect(
    page.getByRole("heading", { name: /Sign In to VeriText Guard/i })
  ).toBeVisible();

  await page.getByLabel(/Email Address/i).fill(email);
  await page.getByLabel(/Password/i).fill(password);
  await page.locator('form button[type="submit"]').click();
}

export async function logoutViaUi(page: Page): Promise<void> {
  await page.getByRole("button", { name: /Log Out/i }).click();
  await expect(
    page.getByRole("heading", { name: /Sign In to VeriText Guard/i })
  ).toBeVisible();
}

export async function expectNoTokensInBrowserStorage(page: Page): Promise<void> {
  const counts = await page.evaluate(() => ({
    local: window.localStorage.length,
    session: window.sessionStorage.length
  }));
  expect(counts.local).toBe(0);
  expect(counts.session).toBe(0);
}
