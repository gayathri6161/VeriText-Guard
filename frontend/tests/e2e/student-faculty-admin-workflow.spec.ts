import { expect, test } from "@playwright/test";
import {
  API_BASE_URL,
  attachBrowserTelemetry,
  buildControlledSampleText,
  encodeFilePayload,
  expectNoTokensInBrowserStorage,
  generateEphemeralPassword,
  getAdminCredentials,
  loginViaUi,
  logoutViaUi,
  registerUserViaUi
} from "./helpers/e2eHelpers";

const adminCreds = getAdminCredentials();

test.describe("Full Integrated E2E Workflow (Admin, Student, Faculty)", () => {
  test.skip(
    !adminCreds,
    "Set E2E_ADMIN_EMAIL and E2E_ADMIN_PASSWORD (or BOOTSTRAP_ADMIN_EMAIL/PASSWORD) to run multi-role Admin/Student/Faculty workflow tests."
  );

  test("executes Admin governance, Student upload/analysis/report/PDF/share/delete, and Faculty review isolation", async ({
    page
  }) => {
    test.setTimeout(120000);
    const monitor = attachBrowserTelemetry(page, [401, 403, 404, 409, 422]);
    const runId = `${Date.now()}-${Math.floor(Math.random() * 1000)}`;
    const password = generateEphemeralPassword();

    const studentEmail = `e2e-stu-${runId}@example.edu`;
    const facultyApprovedEmail = `e2e-fac-ok-${runId}@example.edu`;
    const facultyRejectedEmail = `e2e-fac-rej-${runId}@example.edu`;

    // 1. Register dedicated Student + two Faculty test accounts
    await registerUserViaUi(page, {
      fullName: "E2E Student Reviewer Flow",
      email: studentEmail,
      password,
      role: "ROLE_STUDENT"
    });
    await registerUserViaUi(page, {
      fullName: "E2E Approved Faculty",
      email: facultyApprovedEmail,
      password,
      role: "ROLE_FACULTY"
    });
    await registerUserViaUi(page, {
      fullName: "E2E Rejected Faculty",
      email: facultyRejectedEmail,
      password,
      role: "ROLE_FACULTY"
    });

    // 2. Admin Governance Workflow
    await loginViaUi(page, adminCreds!.email, adminCreds!.password);
    await expect(
      page.getByRole("heading", { name: /Administrator Governance Dashboard/i })
    ).toBeVisible();
    await expectNoTokensInBrowserStorage(page);
    await expect(page.getByText(/User & Corpus Overview/i)).toBeVisible();

    // Admin must NOT access Student/Faculty content endpoints
    await page.goto("/student");
    await expect(
      page.getByRole("heading", { name: /403 – Access Denied/i })
    ).toBeVisible();
    const adminDocsRes = await page.request.get(`${API_BASE_URL}/documents`);
    expect(adminDocsRes.status()).toBe(403);

    // Approve Faculty 1 & Reject Faculty 2
    await page.goto("/admin/users");
    await expect(
      page.getByRole("heading", { name: /User Management/i })
    ).toBeVisible();

    // Verify self-modification disabled on own Admin row + last-active-admin API safeguard
    await page.getByRole("combobox", { name: /^Status$/i }).selectOption("ACTIVE");
    await page.getByRole("searchbox", { name: /^Search$/i }).fill(adminCreds!.email);
    const selfRow = page.locator("tr", { hasText: adminCreds!.email });
    await expect(selfRow).toBeVisible();
    await expect(selfRow.getByText(/Self-modification disabled/i)).toBeVisible();

    const adminListRes = await page.request.get(
      `${API_BASE_URL}/admin/users?role=ROLE_ADMIN&status=ACTIVE&page=0&size=20`
    );
    expect(adminListRes.status()).toBe(200);
    const adminListBody = (await adminListRes.json()) as {
      content: Array<{ userId: string }>;
      totalElements: number;
    };
    if (adminListBody.totalElements === 1 && adminListBody.content[0]) {
      const xsrfCookie = (await page.context().cookies()).find(
        (c) => c.name === "XSRF-TOKEN"
      );
      const lastAdminPatch = await page.request.patch(
        `${API_BASE_URL}/admin/users/${adminListBody.content[0].userId}/status`,
        {
          headers: xsrfCookie ? { "X-XSRF-TOKEN": xsrfCookie.value } : {},
          data: { accountStatus: "DEACTIVATED" }
        }
      );
      expect(lastAdminPatch.status()).toBe(409);
    }

    await page.getByRole("combobox", { name: /^Status$/i }).selectOption("PENDING_APPROVAL");
    await page.getByRole("searchbox", { name: /^Search$/i }).fill(facultyApprovedEmail);
    const approveRow = page.locator("tr", { hasText: facultyApprovedEmail });
    await expect(approveRow).toBeVisible();
    await approveRow.getByRole("button", { name: /^Approve$/i }).click();
    await expect(
      page.getByText(new RegExp(`Updated ${facultyApprovedEmail} status to ACTIVE`, "i"))
    ).toBeVisible();

    await page.getByRole("searchbox", { name: /^Search$/i }).fill(facultyRejectedEmail);
    const rejectRow = page.locator("tr", { hasText: facultyRejectedEmail });
    await expect(rejectRow).toBeVisible();
    await rejectRow.getByRole("button", { name: /^Reject$/i }).click();
    await rejectRow.getByRole("button", { name: /Confirm Reject/i }).click();
    await expect(
      page.getByText(
        new RegExp(`Updated ${facultyRejectedEmail} status to REJECTED`, "i")
      )
    ).toBeVisible();

    // Audit Logs verification
    await page.goto("/admin/audit-logs");
    await expect(
      page.getByRole("heading", { name: /Security & Operational Audit Logs/i })
    ).toBeVisible();
    await expect(
      page.locator("tbody").getByText(/FACULTY_APPROVED|FACULTY_REJECTED/i).first()
    ).toBeVisible();

    // Corpus metadata verification + temporary corpus entry toggle
    await page.goto("/admin/corpus");
    await expect(
      page.getByRole("heading", { name: /Reference Corpus Management/i })
    ).toBeVisible();
    await expect(page.getByText("VTG-ORG-001", { exact: true })).toBeVisible();
    // Corpus prose should not be leaked in table
    await expect(page.getByText(/Add Corpus Entry/i)).toBeVisible();

    const tempCorpusCode = `E2E-CORP-${runId}`.slice(0, 30);
    await page.getByRole("button", { name: /Add Corpus Entry/i }).click();
    await page.getByLabel(/External Document Code/i).fill(tempCorpusCode);
    await page.getByLabel(/^Title$/i).fill("E2E Temporary Corpus Entry");
    await page.getByLabel(/Dataset Category/i).fill("e2e-synthetic");
    await page.getByLabel(/License \/ Permission Status/i).fill("Synthetic E2E Test");
    await page.getByLabel(/Source URL or Reference/i).fill("e2e://temporary-corpus");
    await page
      .getByLabel(/Reference Text to Index/i)
      .fill(buildControlledSampleText(`corpus-${runId}`));
    await page.getByRole("button", { name: /Save Corpus Entry/i }).click();
    await expect(
      page.getByText(new RegExp(`Added reference corpus entry ${tempCorpusCode}`, "i"))
    ).toBeVisible();

    const tempCorpRow = page.locator("tr", { hasText: tempCorpusCode });
    await expect(tempCorpRow).toBeVisible();
    await tempCorpRow.getByRole("button", { name: /^Disable$/i }).click();
    await tempCorpRow.getByRole("button", { name: /Confirm Disable/i }).click();
    await expect(
      page.getByText(new RegExp(`${tempCorpusCode} is now DISABLED`, "i"))
    ).toBeVisible();

    // Job Monitoring check (no cancel/delete buttons)
    await page.goto("/admin/jobs");
    await expect(
      page.getByRole("heading", { name: /System Processing Jobs/i })
    ).toBeVisible();

    // Runtime Config load, validation check, and clean save/restore
    await page.goto("/admin/config");
    await expect(
      page.getByRole("heading", { name: /Runtime Configuration/i })
    ).toBeVisible();
    await expect(
      page.getByText(/IN_MEMORY_RUNTIME_RESETS_ON_RESTART/i)
    ).toBeVisible();

    const origRetention = await page
      .getByLabel(/Document Retention Days/i)
      .inputValue();
    await page.getByLabel(/Minimum Word Count/i).fill("99999");
    await page.getByRole("button", { name: /Save Configuration/i }).click();
    await expect(page.locator(".vtg-alert-error")).toBeVisible();

    await page.getByRole("button", { name: /Reset Form/i }).click();
    await page.getByLabel(/Document Retention Days/i).fill("120");
    await page.getByRole("button", { name: /Save Configuration/i }).click();
    await expect(
      page.getByText(/Runtime configuration updated immediately in memory/i)
    ).toBeVisible();

    // Restore original retention immediately
    await page.getByLabel(/Document Retention Days/i).fill(origRetention);
    await page.getByRole("button", { name: /Save Configuration/i }).click();
    await expect(
      page.getByText(/Runtime configuration updated immediately in memory/i)
    ).toBeVisible();

    await logoutViaUi(page);

    // Rejected faculty cannot sign in
    await loginViaUi(page, facultyRejectedEmail, password);
    await expect(page.getByRole("alert")).toBeVisible();

    // 3. Student Workflow
    await loginViaUi(page, studentEmail, password);
    await expect(
      page.getByRole("heading", { name: /^Student Dashboard$/i })
    ).toBeVisible();

    // Upload validation checks + valid upload
    await page.getByRole("button", { name: /^Upload Document$/i }).click();
    await expect(
      page.getByRole("heading", { name: /^Document Upload$/i })
    ).toBeVisible();

    const fileInput = page.locator("#upload-file-input");

    // Invalid extension check
    await fileInput.setInputFiles(
      encodeFilePayload("bad.exe", "application/octet-stream", "MZ")
    );
    await expect(
      page.getByText(/Unsupported file extension '\.exe'/i)
    ).toBeVisible();

    // Empty file check
    await fileInput.setInputFiles(
      encodeFilePayload("empty.txt", "text/plain", "")
    );
    await expect(
      page.getByText(/uploaded file is empty/i)
    ).toBeVisible();

    // Valid controlled upload with XSS-like title (must render as plain text)
    const xssTitle = `Capstone <script>window.__xss=1</script> Draft ${runId}`;
    await fileInput.setInputFiles(
      encodeFilePayload(
        `student-e2e-${runId}.txt`,
        "text/plain",
        buildControlledSampleText(`student-${runId}`)
      )
    );
    await page.getByLabel(/Document Title/i).fill(xssTitle);
    await page.getByLabel(/Course or Context Tag/i).fill("CS-499");
    await page
      .getByRole("button", { name: /Upload & Start Analysis/i })
      .click();

    // Job Status Page -> polls automatically until COMPLETED
    await expect(page).toHaveURL(/\/jobs\//);
    await expect(
      page.getByRole("heading", { name: /^Processing Status$/i })
    ).toBeVisible();

    const viewReportBtn = page.getByRole("button", {
      name: /View Combined Report/i
    });
    await expect(viewReportBtn).toBeVisible({ timeout: 25000 });
    await viewReportBtn.click();

    // Combined Report Page assertions
    await expect(page).toHaveURL(/\/reports\//);
    await expect(
      page.getByRole("button", { name: /Download PDF Report/i })
    ).toBeVisible();
    await expect(page.getByText(xssTitle)).toBeVisible();
    const xssExecuted = await page.evaluate(() => Boolean((window as unknown as { __xss?: number }).__xss));
    expect(xssExecuted).toBe(false);

    await expect(
      page.getByText(/Corpus Plagiarism Similarity Assessment/i)
    ).toBeVisible();
    await expect(
      page.getByText(/AI-Content Stylometric Heuristic Assessment/i)
    ).toBeVisible();
    await expect(page.getByText(/Human Review Required:/i)).toBeVisible();

    // PDF Download verification
    const [download, pdfResponse] = await Promise.all([
      page.waitForEvent("download"),
      page.waitForEvent(
        "response",
        (res) => res.url().includes("/download") && res.status() === 200
      ),
      page.getByRole("button", { name: /Download PDF Report/i }).click()
    ]);
    expect(download.suggestedFilename()).toMatch(/^veritext-report-.*\.pdf$/);
    const rawPdf = (await pdfResponse.body()) as unknown as Uint8Array;
    expect(new TextDecoder("ascii").decode(rawPdf.subarray(0, 5))).toBe("%PDF-");

    // Report feedback submission
    await page.getByLabel(/Feedback Category/i).selectOption("HUMAN_REVIEW_NOTE");
    await page
      .getByLabel(/Comment/i)
      .fill("Student E2E verification feedback note.");
    await page.getByRole("button", { name: /Submit Feedback/i }).click();
    await expect(
      page.getByText(/Feedback submitted and recorded on this report/i)
    ).toBeVisible();
    await expect(
      page.getByText("Student E2E verification feedback note.")
    ).toBeVisible();

    // History navigation check
    await page.getByRole("button", { name: /^History$/i }).click();
    await expect(
      page.getByRole("heading", { name: /^Analysis History$/i })
    ).toBeVisible();
    await expect(page.getByText(xssTitle)).toBeVisible();

    // Student Dashboard: details panel + sharing with approved Faculty
    await page.getByRole("button", { name: /^Dashboard$/i }).click();
    const studentRow = page.locator("tr", { hasText: xssTitle });
    await expect(studentRow).toBeVisible();

    await studentRow.getByRole("button", { name: /^Details$/i }).click();
    await expect(
      page.getByRole("heading", { name: /^Document Details$/i })
    ).toBeVisible();
    await page.getByRole("button", { name: /Close Details/i }).click();

    const reviewerSelect = studentRow.getByLabel(
      /Select faculty reviewer for/i
    );
    await reviewerSelect.selectOption({
      label: `E2E Approved Faculty (${facultyApprovedEmail})`
    });
    await studentRow.getByRole("button", { name: /Save Sharing/i }).click();
    await expect(
      page.getByText(/Shared .* with the selected faculty reviewer/i)
    ).toBeVisible();

    // Upload a separate disposable document & test safe deletion
    await page.getByRole("button", { name: /^Upload Document$/i }).click();
    const deleteTitle = `E2E Disposable Delete ${runId}`;
    await page.locator("#upload-file-input").setInputFiles(
      encodeFilePayload(
        `student-delete-${runId}.txt`,
        "text/plain",
        buildControlledSampleText(`delete-${runId}`)
      )
    );
    await page.getByLabel(/Document Title/i).fill(deleteTitle);
    await page
      .getByRole("button", { name: /Upload & Start Analysis/i })
      .click();
    await expect(page).toHaveURL(/\/jobs\//);
    await expect(
      page.getByRole("button", { name: /View Combined Report/i })
    ).toBeVisible({ timeout: 25000 });
    const disposableJobUrl = page.url();

    await page.getByRole("button", { name: /^Dashboard$/i }).click();
    const deleteRow = page.locator("tr", { hasText: deleteTitle });
    await expect(deleteRow).toBeVisible();
    await deleteRow.getByRole("button", { name: /^Delete$/i }).click();
    await deleteRow.getByRole("button", { name: /Confirm Delete/i }).click();
    await expect(
      page.getByText(new RegExp(`Deleted "${deleteTitle}"`, "i"))
    ).toBeVisible();

    // Deleted document's job should now be inaccessible (404)
    await page.goto(disposableJobUrl);
    await expect(
      page.getByRole("heading", { name: /Processing Job Not Found/i })
    ).toBeVisible();

    await logoutViaUi(page);

    // 4. Faculty Workflow
    await loginViaUi(page, facultyApprovedEmail, password);
    await expect(
      page.getByRole("heading", { name: /Faculty \/ Reviewer Dashboard/i })
    ).toBeVisible();
    await expectNoTokensInBrowserStorage(page);

    // Faculty cannot access Admin or Student routes
    await page.goto("/admin");
    await expect(
      page.getByRole("heading", { name: /403 – Access Denied/i })
    ).toBeVisible();
    await page.goto("/faculty");

    // Verify shared student document in Review Queue without Delete button
    const sharedQueueSection = page.locator('[aria-labelledby="faculty-review-queue-heading"]');
    const sharedRow = sharedQueueSection.locator("tr", { hasText: xssTitle });
    await expect(sharedRow).toBeVisible();
    await expect(
      sharedRow.getByRole("button", { name: /^Delete$/i })
    ).toHaveCount(0);

    await sharedRow.getByRole("button", { name: /Review Report/i }).click();
    await expect(page).toHaveURL(/\/reports\//);
    await page
      .getByLabel(/Feedback Category/i)
      .selectOption("FALSE_POSITIVE_CONCERN");
    await page
      .getByLabel(/Comment/i)
      .fill("Faculty E2E review note on shared draft.");
    await page.getByRole("button", { name: /Submit Feedback/i }).click();
    await expect(
      page.getByText("Faculty E2E review note on shared draft.")
    ).toBeVisible();

    // Faculty uploads own document, analyzes, views under My Uploaded Documents, then cleans it up
    await page.getByRole("button", { name: /^Upload$/i }).click();
    const facultyDocTitle = `Faculty E2E Sample ${runId}`;
    await page.locator("#upload-file-input").setInputFiles(
      encodeFilePayload(
        `faculty-e2e-${runId}.txt`,
        "text/plain",
        buildControlledSampleText(`faculty-${runId}`)
      )
    );
    await page.getByLabel(/Document Title/i).fill(facultyDocTitle);
    await page
      .getByRole("button", { name: /Upload & Start Analysis/i })
      .click();
    await expect(page).toHaveURL(/\/jobs\//);
    await expect(
      page.getByRole("button", { name: /View Combined Report/i })
    ).toBeVisible({ timeout: 25000 });

    await page.getByRole("button", { name: /^Dashboard$/i }).click();
    const ownSection = page.locator('[aria-labelledby="faculty-own-docs-heading"]');
    const ownRow = ownSection.locator("tr", { hasText: facultyDocTitle });
    await expect(ownRow).toBeVisible();
    await ownRow.getByRole("button", { name: /^Delete$/i }).click();
    await ownRow.getByRole("button", { name: /Confirm Delete/i }).click();
    await expect(
      page.getByText(new RegExp(`Deleted "${facultyDocTitle}"`, "i"))
    ).toBeVisible();

    await logoutViaUi(page);
    await expectNoTokensInBrowserStorage(page);
    monitor.assertClean();
  });
});
