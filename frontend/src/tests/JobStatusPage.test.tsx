import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "../App";
import { registerUnauthorizedHandler } from "../services/apiClient";

const facultyUser = {
  userId: "f-1",
  email: "faculty@example.edu",
  fullName: "Dr. Patel",
  roleName: "ROLE_FACULTY",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const documentDetailResponse = {
  documentId: "doc-123",
  ownerUserId: "s-1",
  authorizedReviewerId: "f-1",
  documentTitle: "Research Paper",
  courseOrContextTag: "CS-499",
  originalFilename: "research-paper.pdf",
  declaredExtension: "pdf",
  detectedMimeType: "application/pdf",
  fileSizeBytes: 4096,
  sha256Checksum: "deadbeef",
  validationStatus: "VALIDATED",
  extractionStatus: "SUCCESS",
  extractionMethod: "pdfbox",
  wordCount: 850,
  characterCount: 5100,
  retentionExpiresAt: "2027-06-23T10:00:00Z",
  uploadedAt: "2026-12-25T10:00:00Z",
  extractedAt: "2026-12-25T10:00:01Z"
};

describe("Substep 8.3 JobStatusPage & useJobPolling", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    jest.restoreAllMocks();
    window.history.replaceState({}, "", "/jobs/job-101");
  });

  afterEach(() => {
    cleanup();
    jest.useRealTimers();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
  });

  it("renders job details, polls every 3s, and stops once COMPLETED", async () => {
    jest.useFakeTimers();

    const fetchMock = jest
      .fn()
      // /auth/me
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(facultyUser)
      })
      // Poll 1: PENDING
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            jobId: "job-101",
            documentId: "doc-123",
            jobStatus: "PENDING",
            createdAt: "2026-12-25T10:00:00Z",
            startedAt: null,
            completedAt: null,
            durationMs: null,
            failureCode: null,
            failureMessage: null,
            reportId: null
          })
      })
      // GET /documents/doc-123 metadata
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(documentDetailResponse)
      })
      // Poll 2: PROCESSING
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            jobId: "job-101",
            documentId: "doc-123",
            jobStatus: "PROCESSING",
            createdAt: "2026-12-25T10:00:00Z",
            startedAt: "2026-12-25T10:00:02Z",
            completedAt: null,
            durationMs: null,
            failureCode: null,
            failureMessage: null,
            reportId: null
          })
      })
      // Poll 3: COMPLETED
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            jobId: "job-101",
            documentId: "doc-123",
            jobStatus: "COMPLETED",
            createdAt: "2026-12-25T10:00:00Z",
            startedAt: "2026-12-25T10:00:02Z",
            completedAt: "2026-12-25T10:00:05Z",
            durationMs: 3000,
            failureCode: null,
            failureMessage: null,
            reportId: "rep-555"
          })
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/jobs/job-101" />);

    expect(await screen.findByText("PENDING")).toBeInTheDocument();
    expect(await screen.findByText("research-paper.pdf")).toBeInTheDocument();
    expect(screen.getByText("job-101")).toBeInTheDocument();

    // Advance 3s -> PROCESSING
    await act(async () => {
      jest.advanceTimersByTime(3000);
    });
    expect(await screen.findByText("PROCESSING")).toBeInTheDocument();
    expect(
      screen.getByText(/Detailed percentage progress is not emitted/i)
    ).toBeInTheDocument();

    // Advance 3s -> COMPLETED
    await act(async () => {
      jest.advanceTimersByTime(3000);
    });
    expect(await screen.findByText("COMPLETED")).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /View Combined Report/i })
    ).toBeInTheDocument();

    const callsAfterCompletion = fetchMock.mock.calls.length;

    // Advance 12 more seconds -> verify polling has completely stopped
    await act(async () => {
      jest.advanceTimersByTime(12000);
    });
    expect(fetchMock).toHaveBeenCalledTimes(callsAfterCompletion);
  });

  it("stops polling on FAILED job and shows retry guidance without inventing a retry endpoint", async () => {
    jest.useFakeTimers();

    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(facultyUser)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            jobId: "job-failed-1",
            documentId: "doc-123",
            jobStatus: "FAILED",
            createdAt: "2026-12-25T10:00:00Z",
            startedAt: "2026-12-25T10:00:01Z",
            completedAt: "2026-12-25T10:00:03Z",
            durationMs: 2000,
            failureCode: "ERR_PROCESSING_TIMEOUT",
            failureMessage: "Worker timed out before completion.",
            reportId: null
          })
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(documentDetailResponse)
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/jobs/job-failed-1" />);

    expect(await screen.findByText("FAILED")).toBeInTheDocument();
    expect(
      screen.getByText(/Worker timed out before completion/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Automatic job retry is not enabled/i)
    ).toBeInTheDocument();

    const calls = fetchMock.mock.calls.length;
    await act(async () => {
      jest.advanceTimersByTime(9000);
    });
    expect(fetchMock).toHaveBeenCalledTimes(calls);
  });

  it("cleans up polling timers on unmount", async () => {
    jest.useFakeTimers();

    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(facultyUser)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            jobId: "job-unmount",
            documentId: "doc-123",
            jobStatus: "PENDING",
            createdAt: "2026-12-25T10:00:00Z",
            startedAt: null,
            completedAt: null,
            durationMs: null,
            failureCode: null,
            failureMessage: null,
            reportId: null
          })
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(documentDetailResponse)
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    const { unmount } = render(<App initialPath="/jobs/job-unmount" />);
    expect(await screen.findByText("PENDING")).toBeInTheDocument();

    const callsBeforeUnmount = fetchMock.mock.calls.length;
    unmount();

    await act(async () => {
      jest.advanceTimersByTime(15000);
    });

    expect(fetchMock).toHaveBeenCalledTimes(callsBeforeUnmount);
  });

  it("recovers from temporary network polling errors without crashing", async () => {
    jest.useFakeTimers();

    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(facultyUser)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            jobId: "job-flaky",
            documentId: "doc-123",
            jobStatus: "PENDING",
            createdAt: "2026-12-25T10:00:00Z",
            startedAt: null,
            completedAt: null,
            durationMs: null,
            failureCode: null,
            failureMessage: null,
            reportId: null
          })
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(documentDetailResponse)
      })
      // Temporary network failure on Poll 2
      .mockRejectedValueOnce(new TypeError("Failed to fetch"))
      // Recovery on Poll 3
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            jobId: "job-flaky",
            documentId: "doc-123",
            jobStatus: "COMPLETED",
            createdAt: "2026-12-25T10:00:00Z",
            startedAt: "2026-12-25T10:00:02Z",
            completedAt: "2026-12-25T10:00:06Z",
            durationMs: 4000,
            failureCode: null,
            failureMessage: null,
            reportId: "rep-900"
          })
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/jobs/job-flaky" />);
    expect(await screen.findByText("PENDING")).toBeInTheDocument();

    await act(async () => {
      jest.advanceTimersByTime(3000);
    });
    expect(
      await screen.findByText(/Temporary connection error.*Retrying automatically/i)
    ).toBeInTheDocument();
    expect(screen.getByText("PENDING")).toBeInTheDocument();

    await act(async () => {
      jest.advanceTimersByTime(3000);
    });
    expect(await screen.findByText("COMPLETED")).toBeInTheDocument();
    expect(
      screen.queryByText(/Temporary connection error/i)
    ).not.toBeInTheDocument();
  });

  it("handles 403 unauthorized job access without logging out the user or continuing polls", async () => {
    jest.useFakeTimers();

    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(facultyUser)
      })
      .mockResolvedValueOnce({
        ok: false,
        status: 403,
        statusText: "Forbidden",
        text: async () =>
          JSON.stringify({
            status: 403,
            errorCode: "ERR_ACCESS_DENIED",
            message: "You do not have permission to access results for this document."
          })
      })
      // FacultyDashboardPage initial loads after navigating Back to Dashboard
      .mockResolvedValue({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            content: [],
            page: 0,
            size: 20,
            totalElements: 0,
            totalPages: 0
          })
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/jobs/job-secret" />);

    expect(
      await screen.findByRole("heading", { name: /^Access Denied$/i })
    ).toBeInTheDocument();
    expect(
      screen.getByText(/You do not have permission to access results for this document/i)
    ).toBeInTheDocument();
    // User remains logged in (AppShell header still shows faculty name and Log Out button)
    expect(screen.getByRole("button", { name: /Log Out/i })).toBeInTheDocument();

    const calls = fetchMock.mock.calls.length;
    await act(async () => {
      jest.advanceTimersByTime(9000);
    });
    expect(fetchMock).toHaveBeenCalledTimes(calls);

    fireEvent.click(screen.getByRole("button", { name: /Back to Dashboard/i }));
    await waitFor(() => {
      expect(window.location.pathname).toBe("/faculty");
    });
    expect(
      await screen.findByText(/No student documents have been explicitly shared with you/i)
    ).toBeInTheDocument();
  });
});
