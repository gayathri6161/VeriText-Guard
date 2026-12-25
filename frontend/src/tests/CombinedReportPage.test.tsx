import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "../App";
import { registerUnauthorizedHandler } from "../services/apiClient";

const studentUser = {
  userId: "s-1",
  email: "student@example.edu",
  fullName: "Alex Rivera",
  roleName: "ROLE_STUDENT",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const sampleReport = {
  reportId: "rep-100",
  jobId: "job-100",
  processingStatus: "COMPLETED",
  durationMs: 1450,
  generatedAt: "2026-12-25T10:05:00Z",
  reportFormat: "PDF",
  humanReviewNotice:
    "VeriText Guard outputs are decision-support signals only. Human review is mandatory.",
  documentInfo: {
    documentId: "doc-100",
    documentTitle: "Ethics <script>alert(1)</script> Essay",
    courseOrContextTag: "PHIL-210",
    originalFilename: "ethics-essay.docx",
    declaredExtension: "docx",
    wordCount: 640,
    characterCount: 4120,
    sha256Checksum: "deadbeef1234",
    uploadedAt: "2026-12-25T10:00:00Z"
  },
  plagiarismAssessment: {
    plagiarismResultId: "plag-100",
    jobId: "job-100",
    overallSimilarityPct: 24.5,
    similarityBand: "MODERATE_SIMILARITY",
    corpusDocCount: 4,
    corpusScopeNotice:
      "Similarity was computed only against 4 enabled local reference corpus documents.",
    algorithmVersion: "ngram-tfidf-v1.0",
    matches: [
      {
        matchId: "m-1",
        externalDocCode: "VTG-ORG-001",
        sourceTitle: "Academic Integrity Baseline Study",
        matchSimilarityPct: 18.2,
        submittedStartOffset: 120,
        submittedEndOffset: 240,
        matchedExcerpt: "Structured honesty <b>excerpt</b> in research writing."
      }
    ]
  },
  aiAssessment: {
    aiResultId: "ai-100",
    jobId: "job-100",
    aiLikelihoodScore: 42.15,
    likelihoodBand: "MODERATE_LIKELIHOOD",
    signalBreakdown: {
      assessmentBasis: "heuristic-stylometric-indicator-uncalibrated",
      sentenceCount: 28,
      wordCount: 640,
      lexicalDiversity: 0.5625
    },
    probabilisticDisclaimer:
      "Uncalibrated heuristic indicator only; NOT proof of AI or human authorship.",
    modelVersion: "stylometric-v1.0"
  }
};

const existingFeedbackList = [
  {
    feedbackId: "fb-1",
    reportId: "rep-100",
    submittedByUserId: "f-1",
    submittedByName: "Dr. Patel",
    feedbackCategory: "HUMAN_REVIEW_NOTE",
    commentText: "Reviewed matched citation formatting manually.",
    createdAt: "2026-12-25T10:15:00Z"
  }
];

describe("Substep 8.4 CombinedReportPage & Feedback", () => {
  const originalFetch = globalThis.fetch;
  const originalCreateObjectURL = URL.createObjectURL;
  const originalRevokeObjectURL = URL.revokeObjectURL;

  beforeEach(() => {
    jest.restoreAllMocks();
    window.history.replaceState({}, "", "/reports/rep-100");
    document.cookie = "XSRF-TOKEN=test-xsrf-token; path=/";
  });

  afterEach(() => {
    cleanup();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
    URL.createObjectURL = originalCreateObjectURL;
    URL.revokeObjectURL = originalRevokeObjectURL;
    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
  });

  it("renders report details, similarity matches, AI disclaimer, existing feedback, and handles HTML safely as text", async () => {
    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(sampleReport)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(existingFeedbackList)
      });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    const { container } = render(<App initialPath="/reports/rep-100" />);

    expect(
      await screen.findByRole("button", { name: /Download PDF Report/i })
    ).toBeInTheDocument();

    expect(screen.getByText(/Ethics <script>alert\(1\)<\/script> Essay/)).toBeInTheDocument();
    expect(container.querySelector("script")).toBeNull();
    expect(screen.getByText("ethics-essay.docx")).toBeInTheDocument();
    expect(screen.getByText("24.5%")).toBeInTheDocument();
    expect(screen.getByText("MODERATE_SIMILARITY")).toBeInTheDocument();
    expect(screen.getByText("Academic Integrity Baseline Study")).toBeInTheDocument();
    expect(
      screen.getByText(/Structured honesty <b>excerpt<\/b> in research writing\./)
    ).toBeInTheDocument();

    expect(screen.getByText("42.15 / 100")).toBeInTheDocument();
    expect(screen.getByText("MODERATE_LIKELIHOOD")).toBeInTheDocument();
    expect(
      screen.getByText(/Uncalibrated heuristic indicator only; NOT proof/i)
    ).toBeInTheDocument();
    expect(screen.getByText(/Human review is mandatory/i)).toBeInTheDocument();
    expect(screen.getByText("0.5625")).toBeInTheDocument();

    expect(await screen.findByText("Dr. Patel")).toBeInTheDocument();
    expect(
      screen.getByText("Reviewed matched citation formatting manually.")
    ).toBeInTheDocument();
  });

  it("handles empty matches, empty signal breakdown, and empty feedback cleanly", async () => {
    const emptyReport = {
      ...sampleReport,
      plagiarismAssessment: {
        ...sampleReport.plagiarismAssessment,
        overallSimilarityPct: 0,
        similarityBand: "NONE_DETECTED",
        matches: []
      },
      aiAssessment: {
        ...sampleReport.aiAssessment,
        signalBreakdown: {}
      }
    };

    globalThis.fetch = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(emptyReport)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify([])
      }) as unknown as typeof fetch;

    render(<App initialPath="/reports/rep-100" />);

    expect(
      await screen.findByText(/No matching passages were found in the available reference corpus/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText(/No stylometric signal breakdown details were recorded/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText(/No feedback has been submitted for this report yet/i)
    ).toBeInTheDocument();
  });

  it("downloads authorized PDF report via apiDownloadBlob and handles PDF failure safely", async () => {
    const pdfBlob = new Blob(["%PDF-1.4"], { type: "application/pdf" });
    URL.createObjectURL = jest.fn(() => "blob:http://localhost/pdf-1");
    URL.revokeObjectURL = jest.fn();
    const anchorClickSpy = jest
      .spyOn(HTMLAnchorElement.prototype, "click")
      .mockImplementation(() => {});

    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(sampleReport)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify([])
      })
      // Successful PDF download
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        headers: new Headers({
          "Content-Disposition": 'attachment; filename="veritext-report-rep-100.pdf"'
        }),
        blob: async () => pdfBlob
      })
      // Failed second download
      .mockResolvedValueOnce({
        ok: false,
        status: 500,
        statusText: "Internal Server Error",
        text: async () =>
          JSON.stringify({
            status: 500,
            errorCode: "ERR_PDF_GENERATION",
            message: "Unable to generate PDF report."
          })
      });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/reports/rep-100" />);

    const downloadBtn = await screen.findByRole("button", {
      name: /Download PDF Report/i
    });
    fireEvent.click(downloadBtn);

    expect(
      await screen.findByText(/Downloaded veritext-report-rep-100\.pdf/i)
    ).toBeInTheDocument();
    expect(URL.createObjectURL).toHaveBeenCalledWith(pdfBlob);
    expect(anchorClickSpy).toHaveBeenCalledTimes(1);
    expect(URL.revokeObjectURL).toHaveBeenCalledWith("blob:http://localhost/pdf-1");

    // Failed download should show error alert while preserving report view
    fireEvent.click(
      screen.getByRole("button", { name: /Download PDF Report/i })
    );
    expect(
      await screen.findByText(/Unable to generate PDF report/i)
    ).toBeInTheDocument();
    expect(
      screen.getByRole("heading", { name: /^Combined Analysis Report$/i })
    ).toBeInTheDocument();
  });

  it("handles loading, network error recovery, and 403 access denied without logging user out", async () => {
    let resolveReport!: (value: unknown) => void;
    const pendingReportPromise = new Promise((resolve) => {
      resolveReport = resolve;
    });

    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      })
      .mockReturnValueOnce(pendingReportPromise)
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
      });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/reports/rep-100" />);

    expect(await screen.findByText(/Loading combined report/i)).toBeInTheDocument();

    await act(async () => {
      resolveReport({
        ok: false,
        status: 500,
        statusText: "Internal Server Error",
        text: async () =>
          JSON.stringify({
            status: 500,
            errorCode: "ERR_INTERNAL",
            message: "Temporary report fetch error."
          })
      });
    });

    expect(
      await screen.findByText(/Temporary report fetch error/i)
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /^Retry$/i }));

    expect(
      await screen.findByRole("heading", { name: /^Access Denied$/i })
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Log Out/i })).toBeInTheDocument();
  });

  it("validates feedback, prevents duplicate submissions, submits feedback, and handles server errors", async () => {
    let resolveSubmit!: (value: unknown) => void;
    const pendingSubmit = new Promise((resolve) => {
      resolveSubmit = resolve;
    });

    const fetchMock = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(sampleReport)
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify([])
      })
      // Submit 1 (deferred to test duplicate-submit lock)
      .mockReturnValueOnce(pendingSubmit)
      // Submit 2 fails on server
      .mockResolvedValueOnce({
        ok: false,
        status: 400,
        statusText: "Bad Request",
        text: async () =>
          JSON.stringify({
            status: 400,
            errorCode: "ERR_VALIDATION_FAILED",
            message: "Invalid feedback submission."
          })
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/reports/rep-100" />);
    await screen.findByRole("button", { name: /Submit Feedback/i });

    // 1. Client validation error when no category is chosen
    fireEvent.click(screen.getByRole("button", { name: /Submit Feedback/i }));
    expect(
      screen.getByText(/Please select a feedback category/i)
    ).toBeInTheDocument();

    // Verify all 4 FeedbackCategory enum options exist
    const select = screen.getByLabelText(/Feedback Category/i);
    expect(screen.getByRole("option", { name: /Helpful assessment/i })).toBeInTheDocument();
    expect(screen.getByRole("option", { name: /False-positive concern/i })).toBeInTheDocument();
    expect(screen.getByRole("option", { name: /Missing reference corpus coverage/i })).toBeInTheDocument();
    expect(screen.getByRole("option", { name: /Human review note/i })).toBeInTheDocument();

    fireEvent.change(select, { target: { value: "FALSE_POSITIVE_CONCERN" } });
    fireEvent.change(screen.getByLabelText(/Comment/i), {
      target: { value: "Technical terminology triggered score." }
    });

    const submitBtn = screen.getByRole("button", { name: /Submit Feedback/i });
    fireEvent.click(submitBtn);
    // Immediate duplicate click while request is in flight
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledTimes(4);
    });
    expect(
      screen.getByRole("button", { name: /Submitting Feedback\.\.\./i })
    ).toBeDisabled();

    await act(async () => {
      resolveSubmit({
        ok: true,
        status: 201,
        text: async () =>
          JSON.stringify({
            feedbackId: "fb-new-1",
            reportId: "rep-100",
            submittedByUserId: "s-1",
            submittedByName: "Alex Rivera",
            feedbackCategory: "FALSE_POSITIVE_CONCERN",
            commentText: "Technical terminology triggered score.",
            createdAt: "2026-12-25T10:20:00Z"
          })
      });
    });

    expect(
      await screen.findByText(/Feedback submitted and recorded on this report/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText("Technical terminology triggered score.")
    ).toBeInTheDocument();
    expect(screen.getByText("False-Positive Concern")).toBeInTheDocument();

    // 2. Second submission returns server error
    fireEvent.change(screen.getByLabelText(/Feedback Category/i), {
      target: { value: "HELPFUL" }
    });
    fireEvent.click(screen.getByRole("button", { name: /Submit Feedback/i }));

    expect(
      await screen.findByText(/Invalid feedback submission/i)
    ).toBeInTheDocument();
  });
});
