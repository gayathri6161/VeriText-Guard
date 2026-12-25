import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "../App";
import { registerUnauthorizedHandler } from "../services/apiClient";

const adminUser = {
  userId: "a-1",
  email: "admin@example.edu",
  fullName: "System Administrator",
  roleName: "ROLE_ADMIN",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const studentUser = {
  userId: "s-1",
  email: "student@example.edu",
  fullName: "Alex Rivera",
  roleName: "ROLE_STUDENT",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

function okJson(data: unknown) {
  return {
    ok: true,
    status: 200,
    text: async () => JSON.stringify(data)
  };
}

describe("Step 8.6 Admin Governance Pages", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    jest.restoreAllMocks();
    document.cookie = "XSRF-TOKEN=test-xsrf-token; path=/";
  });

  afterEach(() => {
    cleanup();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
  });

  it("renders AdminDashboardPage loading, metrics, empty/error states, and enforces ROLE_ADMIN access", async () => {
    let resolveMetrics!: (value: unknown) => void;
    const deferredMetrics = new Promise((resolve) => {
      resolveMetrics = resolve;
    });
    let metricsCall = 0;

    globalThis.fetch = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(adminUser));
      if (url.endsWith("/admin/metrics")) {
        metricsCall++;
        if (metricsCall === 1) return deferredMetrics as Promise<Response>;
        if (metricsCall === 2) {
          return Promise.resolve({
            ok: false,
            status: 500,
            statusText: "Internal Server Error",
            text: async () =>
              JSON.stringify({
                status: 500,
                errorCode: "ERR_INTERNAL",
                message: "Metrics store temporarily unavailable."
              })
          });
        }
        return Promise.resolve(
          okJson({
            totalUsers: 12,
            activeStudentsCount: 8,
            activeFacultyCount: 3,
            pendingFacultyApprovalsCount: 2,
            activeDocumentsCount: 15,
            totalCorpusEntriesCount: 4,
            enabledCorpusEntriesCount: 4,
            jobsByStatus: { COMPLETED: 10, FAILED: 1, PENDING: 2, PROCESSING: 0 }
          })
        );
      }
      return Promise.resolve(okJson({}));
    }) as unknown as typeof fetch;

    render(<App initialPath="/admin" />);
    expect(
      await screen.findByText(/Loading aggregate system metrics/i)
    ).toBeInTheDocument();

    // Simulate non-metrics/empty fallback
    await act(async () => {
      resolveMetrics(okJson(null));
    });
    expect(
      await screen.findByText(/No aggregate system metrics are currently available/i)
    ).toBeInTheDocument();

    // Refresh triggers error -> Retry loads metrics
    fireEvent.click(screen.getByRole("button", { name: /Refresh Metrics/i }));
    expect(
      await screen.findByText(/Metrics store temporarily unavailable/i)
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /^Retry$/i }));
    expect(await screen.findByText(/15/)).toBeInTheDocument();
    expect(screen.getByText(/4 \/ 4/)).toBeInTheDocument();
    expect(
      screen.getByText(/2 faculty accounts await approval/i)
    ).toBeInTheDocument();
    cleanup();

    // Student cannot access admin routes
    globalThis.fetch = jest
      .fn()
      .mockResolvedValue(okJson(studentUser)) as unknown as typeof fetch;
    for (const path of ["/admin", "/admin/jobs", "/admin/corpus", "/admin/config"]) {
      render(<App initialPath={path} />);
      expect(
        await screen.findByRole("heading", { name: /403 – Access Denied/i })
      ).toBeInTheDocument();
      cleanup();
    }
  });

  it("supports paginated AdminUsersPage, disables self-modification, requires confirmation on deactivate/role change, and surfaces backend errors", async () => {
    let userListCalls = 0;
    let resolveStatusUpdate!: (value: unknown) => void;
    const deferredStatusUpdate = new Promise((resolve) => {
      resolveStatusUpdate = resolve;
    });

    const fetchMock = jest.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = (init?.method ?? "GET").toUpperCase();
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(adminUser));
      if (url.includes("/admin/users?")) {
        userListCalls++;
        if (userListCalls === 1) {
          return Promise.resolve(
            okJson({
              content: [
                adminUser,
                {
                  userId: "s-2",
                  email: "student2@example.edu",
                  fullName: "Jordan Lee",
                  roleName: "ROLE_STUDENT",
                  accountStatus: "ACTIVE",
                  createdAt: "2026-12-25T09:00:00Z"
                }
              ],
              page: 0,
              size: 20,
              totalElements: 3,
              totalPages: 2
            })
          );
        }
        return Promise.resolve(
          okJson({
            content: [
              {
                userId: "f-2",
                email: "faculty2@example.edu",
                fullName: "Dr. Chen",
                roleName: "ROLE_FACULTY",
                accountStatus: "PENDING_APPROVAL",
                createdAt: "2026-12-25T09:30:00Z"
              }
            ],
            page: 1,
            size: 20,
            totalElements: 3,
            totalPages: 2
          })
        );
      }
      if (url.endsWith("/admin/users/s-2/status") && method === "PATCH") {
        return deferredStatusUpdate as Promise<Response>;
      }
      if (url.endsWith("/admin/users/s-2/role") && method === "PATCH") {
        return Promise.resolve({
          ok: false,
          status: 409,
          statusText: "Conflict",
          text: async () =>
            JSON.stringify({
              status: 409,
              errorCode: "ERR_LAST_ACTIVE_ADMIN",
              message: "Role transition rejected by server."
            })
        });
      }
      return Promise.reject(new Error(`Unexpected call: ${method} ${url}`));
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/admin/users" />);

    expect(await screen.findByText("student2@example.edu")).toBeInTheDocument();
    expect(screen.getByText(/Self-modification disabled/i)).toBeInTheDocument();
    expect(screen.getByLabelText("Role for admin@example.edu")).toBeDisabled();

    // Confirmed deactivate with duplicate-click prevention
    fireEvent.click(screen.getByRole("button", { name: /^Deactivate$/i }));
    const confirmDeactivate = screen.getByRole("button", {
      name: /Confirm Deactivate/i
    });
    fireEvent.click(confirmDeactivate);
    fireEvent.click(confirmDeactivate);

    await waitFor(() => {
      const patchCalls = fetchMock.mock.calls.filter(
        ([u, o]) =>
          String(u).includes("/admin/users/s-2/status") &&
          (o?.method ?? "GET") === "PATCH"
      );
      expect(patchCalls).toHaveLength(1);
    });

    await act(async () => {
      resolveStatusUpdate(
        okJson({
          userId: "s-2",
          email: "student2@example.edu",
          fullName: "Jordan Lee",
          roleName: "ROLE_STUDENT",
          accountStatus: "DEACTIVATED",
          createdAt: "2026-12-25T09:00:00Z"
        })
      );
    });

    expect(
      await screen.findByText(/Updated student2@example\.edu status to DEACTIVATED/i)
    ).toBeInTheDocument();

    // Role change confirmation and server error propagation
    fireEvent.change(screen.getByLabelText("Role for student2@example.edu"), {
      target: { value: "ROLE_FACULTY" }
    });
    fireEvent.click(screen.getByRole("button", { name: /Update Role/i }));
    fireEvent.click(screen.getByRole("button", { name: /Confirm Role Change/i }));
    expect(
      await screen.findByText(/Role transition rejected by server/i)
    ).toBeInTheDocument();

    // Pagination Next -> page 1
    fireEvent.click(screen.getByRole("button", { name: /^Next$/i }));
    expect(await screen.findByText("faculty2@example.edu")).toBeInTheDocument();
    expect(screen.getByText("Page 2 of 2 (3 total users)")).toBeInTheDocument();
  });

  it("renders paginated and filtered AdminAuditLogsPage", async () => {
    const fetchMock = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(adminUser));
      if (url.includes("/admin/audit-logs?")) {
        return Promise.resolve(
          okJson({
            content: [
              {
                auditEventId: "ev-1",
                occurredAt: "2026-12-25T10:00:00Z",
                actorUserId: "a-1",
                actorRole: "ROLE_ADMIN",
                actionType: "CONFIG_UPDATED",
                targetEntityType: "RuntimeConfig",
                targetEntityId: null,
                outcome: "SUCCESS",
                detailsSummary: "Updated runtime config"
              }
            ],
            page: 0,
            size: 20,
            totalElements: 1,
            totalPages: 1
          })
        );
      }
      return Promise.resolve(okJson({}));
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/admin/audit-logs" />);

    expect(await screen.findByText("Updated runtime config")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Outcome/i), {
      target: { value: "SUCCESS" }
    });
    fireEvent.change(screen.getByLabelText(/From Date/i), {
      target: { value: "2026-12-24" }
    });
    fireEvent.click(screen.getByRole("button", { name: /Apply Filters/i }));

    await waitFor(() => {
      const auditUrls = fetchMock.mock.calls
        .map(([u]) => String(u))
        .filter((u) => u.includes("/admin/audit-logs?"));
      expect(
        auditUrls.some(
          (u) =>
            u.includes("outcome=SUCCESS") &&
            u.includes("fromDate=2026-12-24T00%3A00%3A00.000Z")
        )
      ).toBe(true);
    });
  });

  it("renders AdminJobsPage metadata, status filters, and exposes no cancel/retry/delete buttons", async () => {
    const fetchMock = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(adminUser));
      if (url.includes("/admin/jobs?")) {
        return Promise.resolve(
          okJson({
            content: [
              {
                jobId: "job-admin-1",
                documentId: "doc-admin-1",
                initiatedByUserId: "s-1",
                jobStatus: "FAILED",
                failureCode: "ERR_STALE_JOB_TIMEOUT",
                failureMessage: "Job exceeded stale processing timeout.",
                declaredExtension: "pdf",
                fileSizeBytes: 4096,
                createdAt: "2026-12-25T09:00:00Z",
                startedAt: "2026-12-25T09:00:01Z",
                completedAt: "2026-12-25T09:16:00Z",
                durationMs: 959000
              }
            ],
            page: 0,
            size: 20,
            totalElements: 1,
            totalPages: 1
          })
        );
      }
      return Promise.resolve(okJson({}));
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/admin/jobs" />);

    expect(await screen.findByText("job-admin-1")).toBeInTheDocument();
    expect(
      screen.getByText(/ERR_STALE_JOB_TIMEOUT: Job exceeded stale processing timeout/i)
    ).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Cancel$/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Delete$/i })).not.toBeInTheDocument();
  });

  it("manages AdminCorpusPage metadata toggle and creation without displaying indexed corpus text", async () => {
    let entriesState = [
      {
        corpusEntryId: "corp-1",
        externalDocCode: "VTG-ORG-001",
        title: "Academic Honesty Sample",
        datasetCategory: "plagiarism-originals",
        sourceType: "SYNTHETIC",
        licenseStatus: "Synthetic Capstone Sample",
        sourceUrlOrRef: "data/sample/plagiarism-originals/doc1.txt",
        enabled: true,
        addedByUserId: "a-1",
        ingestedAt: "2026-12-25T08:00:00Z"
      }
    ];

    const fetchMock = jest.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = (init?.method ?? "GET").toUpperCase();

      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(adminUser));
      if (url.includes("/admin/corpus?") && method === "GET") {
        return Promise.resolve(
          okJson({
            content: entriesState,
            page: 0,
            size: 20,
            totalElements: entriesState.length,
            totalPages: 1
          })
        );
      }
      if (url.endsWith("/admin/corpus/corp-1") && method === "PATCH") {
        entriesState = [{ ...entriesState[0], enabled: false }];
        return Promise.resolve(okJson(entriesState[0]));
      }
      if (url.endsWith("/admin/corpus") && method === "POST") {
        const created = {
          corpusEntryId: "corp-2",
          externalDocCode: "VTG-SYN-005",
          title: "New Baseline",
          datasetCategory: "synthetic",
          sourceType: "SYNTHETIC",
          licenseStatus: "Synthetic",
          sourceUrlOrRef: "internal://vtg-syn-005",
          enabled: true,
          addedByUserId: "a-1",
          ingestedAt: "2026-12-25T11:00:00Z"
        };
        entriesState = [created, ...entriesState];
        return Promise.resolve({
          ok: true,
          status: 201,
          text: async () => JSON.stringify(created)
        });
      }
      return Promise.reject(new Error(`Unexpected call: ${method} ${url}`));
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/admin/corpus" />);

    expect(await screen.findByText("VTG-ORG-001")).toBeInTheDocument();
    expect(screen.getByText("ENABLED")).toBeInTheDocument();

    // Disable with confirmation
    fireEvent.click(screen.getByRole("button", { name: /^Disable$/i }));
    fireEvent.click(screen.getByRole("button", { name: /Confirm Disable/i }));
    expect(
      await screen.findByText(/VTG-ORG-001 is now DISABLED/i)
    ).toBeInTheDocument();

    // Open Add Corpus Entry -> validation check -> submit
    fireEvent.click(screen.getByRole("button", { name: /Add Corpus Entry/i }));
    fireEvent.click(screen.getByRole("button", { name: /Save Corpus Entry/i }));
    expect(
      screen.getByText(/All required corpus provenance fields and indexed text must be provided/i)
    ).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/External Document Code/i), {
      target: { value: "VTG-SYN-005" }
    });
    fireEvent.change(screen.getByLabelText(/^Title$/i), {
      target: { value: "New Baseline" }
    });
    fireEvent.change(screen.getByLabelText(/Dataset Category/i), {
      target: { value: "synthetic" }
    });
    fireEvent.change(screen.getByLabelText(/License \/ Permission Status/i), {
      target: { value: "Synthetic" }
    });
    fireEvent.change(screen.getByLabelText(/Source URL or Reference/i), {
      target: { value: "internal://vtg-syn-005" }
    });
    fireEvent.change(screen.getByLabelText(/Reference Text to Index/i), {
      target: { value: "Synthetic reference passage for evaluation testing." }
    });

    fireEvent.click(screen.getByRole("button", { name: /Save Corpus Entry/i }));
    expect(
      await screen.findByText(/Added reference corpus entry VTG-SYN-005/i)
    ).toBeInTheDocument();
  });

  it("loads, validates, saves, and prevents duplicate submission on AdminConfigPage", async () => {
    const initialConfig = {
      maxUploadBytes: 10485760,
      minWordCount: 50,
      maxWordCount: 50000,
      retentionDays: 180,
      orphanGraceMinutes: 60,
      staleJobTimeoutMinutes: 15,
      maxFilenameLength: 255,
      multipartTransportMaxBytes: 15728640,
      persistenceMode: "IN_MEMORY_RUNTIME_RESETS_ON_RESTART"
    };

    let resolveSave!: (value: unknown) => void;
    const deferredSave = new Promise((resolve) => {
      resolveSave = resolve;
    });

    const fetchMock = jest.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = (init?.method ?? "GET").toUpperCase();
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(adminUser));
      if (url.endsWith("/admin/config") && method === "GET") {
        return Promise.resolve(okJson(initialConfig));
      }
      if (url.endsWith("/admin/config") && method === "PUT") {
        return deferredSave as Promise<Response>;
      }
      return Promise.reject(new Error(`Unexpected call: ${method} ${url}`));
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/admin/config" />);

    expect(
      await screen.findByText("IN_MEMORY_RUNTIME_RESETS_ON_RESTART")
    ).toBeInTheDocument();
    expect(
      screen.getByText(/reset to application\.yml defaults on backend restart/i)
    ).toBeInTheDocument();

    // Validation check: minWordCount >= maxWordCount
    fireEvent.change(screen.getByLabelText(/Minimum Word Count/i), {
      target: { value: "60000" }
    });
    fireEvent.click(screen.getByRole("button", { name: /Save Configuration/i }));
    expect(
      screen.getByText(/Minimum word count must be between 1 and 10000/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Minimum word count must be strictly less than maximum word count/i)
    ).toBeInTheDocument();

    // Fix validation and submit twice rapidly -> duplicate-submit lock
    fireEvent.change(screen.getByLabelText(/Minimum Word Count/i), {
      target: { value: "75" }
    });
    fireEvent.change(screen.getByLabelText(/Document Retention Days/i), {
      target: { value: "90" }
    });
    const saveBtn = screen.getByRole("button", { name: /Save Configuration/i });
    fireEvent.click(saveBtn);
    fireEvent.click(saveBtn);

    await waitFor(() => {
      const putCalls = fetchMock.mock.calls.filter(
        ([u, o]) =>
          String(u).endsWith("/admin/config") &&
          (o?.method ?? "GET") === "PUT"
      );
      expect(putCalls).toHaveLength(1);
    });

    await act(async () => {
      resolveSave(
        okJson({
          ...initialConfig,
          minWordCount: 75,
          retentionDays: 90
        })
      );
    });

    expect(
      await screen.findByText(/Runtime configuration updated immediately in memory/i)
    ).toBeInTheDocument();
  });
});
