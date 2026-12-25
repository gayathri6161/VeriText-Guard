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

const adminUser = {
  userId: "a-1",
  email: "admin@example.edu",
  fullName: "Admin User",
  roleName: "ROLE_ADMIN",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const sampleHistory = {
  content: [
    {
      documentId: "doc-1",
      ownerUserId: "s-1",
      authorizedReviewerId: null,
      sharedWithCurrentUser: false,
      jobId: "job-1",
      reportId: "rep-1",
      documentTitle: "Thesis Proposal",
      courseOrContextTag: "CS-499",
      declaredExtension: "pdf",
      validationStatus: "VALIDATED",
      jobStatus: "COMPLETED",
      overallSimilarityPct: 12.5,
      similarityBand: "LOW_SIMILARITY",
      aiLikelihoodScore: 22.0,
      likelihoodBand: "LOW_LIKELIHOOD",
      uploadedAt: "2026-12-25T09:30:00Z",
      analyzedAt: "2026-12-25T09:31:00Z"
    }
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1
};

const sampleDocs = {
  content: [
    {
      documentId: "doc-1",
      ownerUserId: "s-1",
      authorizedReviewerId: null,
      documentTitle: "Thesis Proposal",
      courseOrContextTag: "CS-499",
      originalFilename: "thesis-proposal.pdf",
      declaredExtension: "pdf",
      fileSizeBytes: 2048,
      validationStatus: "VALIDATED",
      extractionStatus: "SUCCESS",
      wordCount: 510,
      uploadedAt: "2026-12-25T09:30:00Z"
    }
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1
};

const sampleReviewers = [
  {
    userId: "f-1",
    fullName: "Dr. Patel",
    email: "patel@example.edu"
  }
];

const sampleDetail = {
  documentId: "doc-1",
  ownerUserId: "s-1",
  authorizedReviewerId: null,
  documentTitle: "Thesis Proposal",
  courseOrContextTag: "CS-499",
  originalFilename: "thesis-proposal.pdf",
  declaredExtension: "pdf",
  detectedMimeType: "application/pdf",
  fileSizeBytes: 2048,
  sha256Checksum: "abc123def456",
  validationStatus: "VALIDATED",
  extractionStatus: "SUCCESS",
  extractionMethod: "pdfbox",
  wordCount: 510,
  characterCount: 3100,
  retentionExpiresAt: "2027-06-23T09:30:00Z",
  uploadedAt: "2026-12-25T09:30:00Z",
  extractedAt: "2026-12-25T09:30:05Z"
};

function okJson(data: unknown) {
  return {
    ok: true,
    status: 200,
    text: async () => JSON.stringify(data)
  };
}

describe("Step 8.5 StudentDashboardPage", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    jest.restoreAllMocks();
    window.history.replaceState({}, "", "/student");
    document.cookie = "XSRF-TOKEN=test-xsrf-token; path=/";
  });

  afterEach(() => {
    cleanup();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
  });

  it("renders loading state, summary cards, documents, details, sharing update, and deletion with duplicate-action prevention", async () => {
    let resolveHistory!: (value: unknown) => void;
    const deferredHistory = new Promise((resolve) => {
      resolveHistory = resolve;
    });

    let resolveShare!: (value: unknown) => void;
    const deferredShare = new Promise((resolve) => {
      resolveShare = resolve;
    });

    const fetchMock = jest.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = (init?.method ?? "GET").toUpperCase();

      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(studentUser));
      if (url.includes("/history")) return deferredHistory as Promise<Response>;
      if (url.endsWith("/documents?page=0&size=20")) {
        return Promise.resolve(okJson(sampleDocs));
      }
      if (url.endsWith("/reviewers")) {
        return Promise.resolve(okJson(sampleReviewers));
      }
      if (url.endsWith("/documents/doc-1") && method === "GET") {
        return Promise.resolve(okJson(sampleDetail));
      }
      if (url.endsWith("/documents/doc-1/reviewer") && method === "PATCH") {
        return deferredShare as Promise<Response>;
      }
      if (url.endsWith("/documents/doc-1") && method === "DELETE") {
        return Promise.resolve({
          ok: true,
          status: 204,
          text: async () => ""
        });
      }
      return Promise.reject(new Error(`Unexpected request: ${method} ${url}`));
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/student" />);

    expect(
      await screen.findByText(/Loading your student documents/i)
    ).toBeInTheDocument();

    await act(async () => {
      resolveHistory(okJson(sampleHistory));
    });

    expect(await screen.findByText("Thesis Proposal")).toBeInTheDocument();
    expect(screen.getByText(/thesis-proposal\.pdf/i)).toBeInTheDocument();

    // Open document details
    fireEvent.click(screen.getByRole("button", { name: /^Details$/i }));
    expect(await screen.findByText("abc123def456")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Close Details/i }));

    // Update reviewer sharing and verify duplicate click prevention
    fireEvent.change(
      screen.getByLabelText(/Select faculty reviewer for Thesis Proposal/i),
      { target: { value: "f-1" } }
    );
    const saveShareBtn = screen.getByRole("button", { name: /Save Sharing/i });
    fireEvent.click(saveShareBtn);
    fireEvent.click(saveShareBtn);

    await waitFor(() => {
      const patchCalls = fetchMock.mock.calls.filter(
        ([u, o]) =>
          String(u).includes("/reviewer") && (o?.method ?? "GET") === "PATCH"
      );
      expect(patchCalls).toHaveLength(1);
    });

    await act(async () => {
      resolveShare(
        okJson({
          ...sampleDetail,
          authorizedReviewerId: "f-1"
        })
      );
    });

    expect(
      await screen.findByText(/Shared "Thesis Proposal" with the selected faculty reviewer/i)
    ).toBeInTheDocument();

    // Delete with confirmation
    fireEvent.click(screen.getByRole("button", { name: /^Delete$/i }));
    fireEvent.click(screen.getByRole("button", { name: /Confirm Delete/i }));

    expect(
      await screen.findByText(/Deleted "Thesis Proposal" and purged its extracted text/i)
    ).toBeInTheDocument();
    expect(screen.queryByText("thesis-proposal.pdf")).not.toBeInTheDocument();
  });

  it("renders empty state when student has uploaded no documents", async () => {
    globalThis.fetch = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(studentUser));
      if (url.includes("/history") || url.includes("/documents?")) {
        return Promise.resolve(
          okJson({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
        );
      }
      if (url.endsWith("/reviewers")) return Promise.resolve(okJson([]));
      return Promise.resolve(okJson({}));
    }) as unknown as typeof fetch;

    render(<App initialPath="/student" />);

    expect(
      await screen.findByText(/You have not uploaded any documents yet/i)
    ).toBeInTheDocument();

    fireEvent.click(
      screen.getByRole("button", { name: /Upload Your First Document/i })
    );
    await waitFor(() => {
      expect(window.location.pathname).toBe("/upload");
    });
  });

  it("renders error state with Retry recovery and rejects non-student Admin role", async () => {
    let failLoad = true;
    globalThis.fetch = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(studentUser));
      if (url.includes("/history") || url.includes("/documents?")) {
        if (failLoad) {
          return Promise.resolve({
            ok: false,
            status: 500,
            statusText: "Internal Server Error",
            text: async () =>
              JSON.stringify({
                status: 500,
                errorCode: "ERR_INTERNAL",
                message: "Student document list unavailable."
              })
          });
        }
        return Promise.resolve(okJson(sampleHistory));
      }
      if (url.endsWith("/reviewers")) return Promise.resolve(okJson([]));
      return Promise.resolve(okJson({}));
    }) as unknown as typeof fetch;

    render(<App initialPath="/student" />);

    expect(
      await screen.findByText(/Student document list unavailable/i)
    ).toBeInTheDocument();

    failLoad = false;
    fireEvent.click(screen.getByRole("button", { name: /^Retry$/i }));
    expect(await screen.findByText("Thesis Proposal")).toBeInTheDocument();
    cleanup();

    // Admin must NOT access Student dashboard
    globalThis.fetch = jest
      .fn()
      .mockResolvedValue(okJson(adminUser)) as unknown as typeof fetch;
    render(<App initialPath="/student" />);
    expect(
      await screen.findByRole("heading", { name: /403 – Access Denied/i })
    ).toBeInTheDocument();
  });
});
