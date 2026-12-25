import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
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

const page0Items = [
  {
    documentId: "doc-1",
    ownerUserId: "s-1",
    authorizedReviewerId: "f-1",
    sharedWithCurrentUser: true,
    jobId: "job-1",
    reportId: "rep-1",
    documentTitle: "Shared Capstone Essay",
    courseOrContextTag: "CS-499",
    declaredExtension: "pdf",
    validationStatus: "VALIDATED",
    jobStatus: "COMPLETED",
    overallSimilarityPct: 14.2,
    similarityBand: "LOW_SIMILARITY",
    aiLikelihoodScore: 28.0,
    likelihoodBand: "LOW_LIKELIHOOD",
    uploadedAt: "2026-12-24T10:00:00Z",
    analyzedAt: "2026-12-24T10:01:00Z"
  },
  {
    documentId: "doc-2",
    ownerUserId: "f-1",
    authorizedReviewerId: null,
    sharedWithCurrentUser: false,
    jobId: "job-2",
    reportId: null,
    documentTitle: "Syllabus Draft",
    courseOrContextTag: null,
    declaredExtension: "docx",
    validationStatus: "VALIDATED",
    jobStatus: "PENDING",
    overallSimilarityPct: null,
    similarityBand: null,
    aiLikelihoodScore: null,
    likelihoodBand: null,
    uploadedAt: "2026-12-25T08:00:00Z",
    analyzedAt: null
  }
];

const page1Items = [
  {
    documentId: "doc-3",
    ownerUserId: "f-1",
    authorizedReviewerId: null,
    sharedWithCurrentUser: false,
    jobId: "job-3",
    reportId: "rep-3",
    documentTitle: "Older Literature Review",
    courseOrContextTag: "ENG-300",
    declaredExtension: "txt",
    validationStatus: "VALIDATED",
    jobStatus: "COMPLETED",
    overallSimilarityPct: 4.5,
    similarityBand: "LOW_SIMILARITY",
    aiLikelihoodScore: 19.5,
    likelihoodBand: "LOW_LIKELIHOOD",
    uploadedAt: "2026-12-20T12:00:00Z",
    analyzedAt: "2026-12-20T12:02:00Z"
  }
];

describe("Substep 8.4 HistoryPage", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    jest.restoreAllMocks();
    window.history.replaceState({}, "", "/history");
  });

  afterEach(() => {
    cleanup();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
  });

  it("renders history items with shared indicator and supports navigation to report and job status", async () => {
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
            content: page0Items,
            page: 0,
            size: 20,
            totalElements: 2,
            totalPages: 1
          })
      })
      // GET /reports/rep-1 after clicking View Report
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            reportId: "rep-1",
            jobId: "job-1",
            processingStatus: "COMPLETED",
            durationMs: 500,
            generatedAt: "2026-12-24T10:01:00Z",
            reportFormat: "PDF",
            humanReviewNotice: "Human review required.",
            documentInfo: {
              documentId: "doc-1",
              documentTitle: "Shared Capstone Essay",
              courseOrContextTag: "CS-499",
              originalFilename: "shared.pdf",
              declaredExtension: "pdf",
              wordCount: 500,
              characterCount: 3000,
              sha256Checksum: "abc",
              uploadedAt: "2026-12-24T10:00:00Z"
            },
            plagiarismAssessment: {
              plagiarismResultId: "p-1",
              jobId: "job-1",
              overallSimilarityPct: 14.2,
              similarityBand: "LOW_SIMILARITY",
              corpusDocCount: 4,
              corpusScopeNotice: "4 corpus docs",
              algorithmVersion: "v1",
              matches: []
            },
            aiAssessment: {
              aiResultId: "a-1",
              jobId: "job-1",
              aiLikelihoodScore: 28,
              likelihoodBand: "LOW_LIKELIHOOD",
              signalBreakdown: {},
              probabilisticDisclaimer: "Heuristic only.",
              modelVersion: "v1"
            }
          })
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify([])
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/history" />);

    expect(
      await screen.findByText("Shared Capstone Essay")
    ).toBeInTheDocument();
    expect(screen.getByText("Shared with you")).toBeInTheDocument();
    expect(screen.getByText("14.2%")).toBeInTheDocument();
    expect(screen.getByText("Syllabus Draft")).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /View Job Status/i })
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /View Report/i }));

    await waitFor(() => {
      expect(window.location.pathname).toBe("/reports/rep-1");
    });
    expect(
      await screen.findByRole("button", { name: /Download PDF Report/i })
    ).toBeInTheDocument();
  });

  it("renders empty state when no history entries exist", async () => {
    globalThis.fetch = jest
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
            content: [],
            page: 0,
            size: 20,
            totalElements: 0,
            totalPages: 0
          })
      }) as unknown as typeof fetch;

    render(<App initialPath="/history" />);

    expect(
      await screen.findByText(/No history entries match your current view/i)
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Upload Your First Document/i })
    ).toBeInTheDocument();
  });

  it("supports date filters, search/status filtering, and preserves filters across pagination", async () => {
    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(facultyUser)
      })
      // Initial unfiltered load (page 0)
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            content: page0Items,
            page: 0,
            size: 20,
            totalElements: 3,
            totalPages: 2
          })
      })
      // Filtered load (page 0)
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            content: page0Items,
            page: 0,
            size: 20,
            totalElements: 3,
            totalPages: 2
          })
      })
      // Next page (page 1) with same filters
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            content: page1Items,
            page: 1,
            size: 20,
            totalElements: 3,
            totalPages: 2
          })
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/history" />);

    expect(await screen.findByText("Page 1 of 2 (3 total documents)")).toBeInTheDocument();

    // Invalid date range client guard
    fireEvent.change(screen.getByLabelText(/From Date/i), {
      target: { value: "2026-12-25" }
    });
    fireEvent.change(screen.getByLabelText(/To Date/i), {
      target: { value: "2026-12-20" }
    });
    fireEvent.click(screen.getByRole("button", { name: /Apply Filters/i }));
    expect(
      screen.getByText(/From date must not be after To date/i)
    ).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(2);

    // Valid filter application
    fireEvent.change(screen.getByLabelText(/Search/i), {
      target: { value: "Capstone" }
    });
    fireEvent.change(screen.getByLabelText(/Job Status/i), {
      target: { value: "COMPLETED" }
    });
    fireEvent.change(screen.getByLabelText(/From Date/i), {
      target: { value: "2026-12-01" }
    });
    fireEvent.change(screen.getByLabelText(/To Date/i), {
      target: { value: "2026-12-25" }
    });
    fireEvent.click(screen.getByRole("button", { name: /Apply Filters/i }));

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledTimes(3);
    });
    const filterUrl = String(fetchMock.mock.calls[2][0]);
    expect(filterUrl).toContain("status=COMPLETED");
    expect(filterUrl).toContain("search=Capstone");
    expect(filterUrl).toContain("fromDate=2026-12-01T00%3A00%3A00.000Z");
    expect(filterUrl).toContain("toDate=2026-12-25T23%3A59%3A59.999Z");
    expect(filterUrl).toContain("page=0");

    const nextBtn = await screen.findByRole("button", { name: /^Next$/i });
    fireEvent.click(nextBtn);

    expect(
      await screen.findByText("Older Literature Review")
    ).toBeInTheDocument();
    expect(screen.getByText("Page 2 of 2 (3 total documents)")).toBeInTheDocument();

    const page1Url = String(fetchMock.mock.calls[3][0]);
    expect(page1Url).toContain("status=COMPLETED");
    expect(page1Url).toContain("search=Capstone");
    expect(page1Url).toContain("page=1");
  });

  it("displays loading and API error state when history fails to load", async () => {
    let resolveHistory!: (value: unknown) => void;
    const pendingHistory = new Promise((resolve) => {
      resolveHistory = resolve;
    });

    globalThis.fetch = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(facultyUser)
      })
      .mockReturnValueOnce(pendingHistory) as unknown as typeof fetch;

    render(<App initialPath="/history" />);

    expect(await screen.findByText(/Loading document history/i)).toBeInTheDocument();

    resolveHistory({
      ok: false,
      status: 500,
      statusText: "Internal Server Error",
      text: async () =>
        JSON.stringify({
          status: 500,
          errorCode: "ERR_INTERNAL",
          message: "Unable to query document history."
        })
    });

    expect(
      await screen.findByText(/Unable to query document history/i)
    ).toBeInTheDocument();
  });
});
