import { expect, test } from "@playwright/test";
import {
  API_BASE_URL,
  attachBrowserTelemetry,
  expectNoTokensInBrowserStorage,
  generateEphemeralPassword,
  loginViaUi,
  logoutViaUi,
  registerUserViaUi
} from "./helpers/e2eHelpers";

test.describe("Authentication, Session Lifecycle, CSRF, and Authorization", () => {
  test("rejects unauthenticated API calls and blocks CSRF-missing mutations", async ({
    request
  }) => {
    const unauthDocs = await request.get(`${API_BASE_URL}/documents`);
    expect(unauthDocs.status()).toBe(401);

    const unauthHistory = await request.get(`${API_BASE_URL}/history`);
    expect(unauthHistory.status()).toBe(401);

    const unauthAdmin = await request.get(`${API_BASE_URL}/admin/metrics`);
    expect(unauthAdmin.status()).toBe(401);

    // State-changing request without CSRF token must be rejected
    const missingCsrfRegister = await request.post(
      `${API_BASE_URL}/auth/login`,
      {
        data: { email: "nobody@example.edu", password: "InvalidPassword!1" }
      }
    );
    expect(missingCsrfRegister.status()).toBe(403);
  });

  test("handles invalid login, student registration, reload persistence, session expiry, and role isolation", async ({
    page
  }) => {
    const monitor = attachBrowserTelemetry(page, [401, 403]);
    const runId = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
    const studentEmail = `e2e-auth-student-${runId}@example.edu`;
    const pendingFacultyEmail = `e2e-auth-pending-${runId}@example.edu`;
    const password = generateEphemeralPassword();

    // Register active student and pending faculty
    await registerUserViaUi(page, {
      fullName: "E2E Auth Student",
      email: studentEmail,
      password,
      role: "ROLE_STUDENT"
    });

    await registerUserViaUi(page, {
      fullName: "E2E Pending Faculty",
      email: pendingFacultyEmail,
      password,
      role: "ROLE_FACULTY"
    });
    await expect(
      page.getByText(/pending administrator approval/i)
    ).toBeVisible();

    // Pending faculty cannot log in before admin approval
    await loginViaUi(page, pendingFacultyEmail, password);
    await expect(page.getByRole("alert")).toContainText(/pending/i);
    await expectNoTokensInBrowserStorage(page);

    // Invalid password rejection
    await loginViaUi(page, studentEmail, "WrongPassword!999");
    await expect(page.getByRole("alert")).toBeVisible();
    await expectNoTokensInBrowserStorage(page);

    // Valid student login -> lands on Student Dashboard
    await loginViaUi(page, studentEmail, password);
    await expect(
      page.getByRole("heading", { name: /^Student Dashboard$/i })
    ).toBeVisible();
    await expectNoTokensInBrowserStorage(page);

    // Session persists across navigation and page reload
    await page.getByRole("button", { name: /^History$/i }).click();
    await expect(
      page.getByRole("heading", { name: /^Analysis History$/i })
    ).toBeVisible();
    await page.reload();
    await expect(
      page.getByRole("heading", { name: /^Analysis History$/i })
    ).toBeVisible();

    // Student cannot access Faculty or Admin routes
    await page.goto("/faculty");
    await expect(
      page.getByRole("heading", { name: /403 – Access Denied/i })
    ).toBeVisible();

    await page.goto("/admin");
    await expect(
      page.getByRole("heading", { name: /403 – Access Denied/i })
    ).toBeVisible();

    // Simulated session expiration by clearing cookies -> Refresh triggers 401 redirect to /login
    await page.goto("/history");
    const refreshBtn = page.getByRole("button", { name: /^Refresh$/i });
    await expect(refreshBtn).toBeEnabled();
    await page.context().clearCookies();
    await refreshBtn.click();
    await expect(
      page.getByRole("heading", { name: /Sign In to VeriText Guard/i })
    ).toBeVisible();
    await expect(page.getByText(/Your session has expired/i)).toBeVisible();

    // Log back in and verify clean logout
    await loginViaUi(page, studentEmail, password);
    await expect(
      page.getByRole("heading", { name: /^Student Dashboard$/i })
    ).toBeVisible();
    await logoutViaUi(page);

    await page.goto("/student");
    await expect(
      page.getByRole("heading", { name: /Sign In to VeriText Guard/i })
    ).toBeVisible();

    monitor.assertClean();
  });
});
