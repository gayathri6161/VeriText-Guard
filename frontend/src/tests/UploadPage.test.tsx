import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "../App";
import { registerUnauthorizedHandler } from "../services/apiClient";
import { MAX_UPLOAD_BYTES } from "../utils/fileValidation";

const studentUser = {
  userId: "s-1",
  email: "student@example.edu",
  fullName: "Alex Rivera",
  roleName: "ROLE_STUDENT",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const uploadedDocResponse = {
  documentId: "doc-123",
  documentTitle: "Capstone Draft",
  originalFilename: "essay.pdf",
  declaredExtension: "pdf",
  fileSizeBytes: 2048,
  sha256Checksum: "abc123",
  validationStatus: "VALIDATED",
  extractionStatus: "SUCCESS",
  wordCount: 420,
  uploadedAt: "2026-12-25T10:00:00Z"
};

const queuedJobResponse = {
  jobId: "job-789",
  documentId: "doc-123",
  jobStatus: "PENDING",
  createdAt: "2026-12-25T10:00:02Z",
  startedAt: null,
  completedAt: null,
  durationMs: null,
  failureCode: null,
  failureMessage: null,
  reportId: null
};

describe("Substep 8.3 UploadPage", () => {
  const originalFetch = globalThis.fetch;
  const originalXhr = globalThis.XMLHttpRequest;

  beforeEach(() => {
    jest.restoreAllMocks();
    window.history.replaceState({}, "", "/upload");
    document.cookie = "XSRF-TOKEN=test-xsrf-token; path=/";
  });

  afterEach(() => {
    cleanup();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
    globalThis.XMLHttpRequest = originalXhr;
    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
  });

  function mockStudentBootstrap(extraResponses: Array<unknown> = []) {
    const fetchMock = jest.fn().mockResolvedValueOnce({
      ok: true,
      status: 200,
      text: async () => JSON.stringify(studentUser)
    });
    for (const resp of extraResponses) {
      fetchMock.mockResolvedValueOnce(resp);
    }
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    return fetchMock;
  }

  it("renders the upload page for authorized Student users with disabled submit initially", async () => {
    mockStudentBootstrap();

    render(<App initialPath="/upload" />);

    expect(
      await screen.findByRole("heading", { name: /^Document Upload$/i })
    ).toBeInTheDocument();
    expect(screen.getByText(/Supported formats: TXT, text-based PDF, and DOCX/i)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Browse File/i })).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Upload & Start Analysis/i })
    ).toBeDisabled();
  });

  it("supports file selection via input and file removal/replacement", async () => {
    mockStudentBootstrap();
    render(<App initialPath="/upload" />);

    const input = (await screen.findByLabelText(/Document File/i)) as HTMLInputElement;
    const validFile = new File(["academic content body"], "essay.txt", {
      type: "text/plain"
    });

    fireEvent.change(input, { target: { files: [validFile] } });

    expect(screen.getByText("essay.txt")).toBeInTheDocument();
    expect(screen.getByText(/21 B/i)).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Upload & Start Analysis/i })
    ).toBeEnabled();

    fireEvent.click(screen.getByRole("button", { name: /Remove File/i }));
    expect(screen.queryByText("essay.txt")).not.toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Upload & Start Analysis/i })
    ).toBeDisabled();
  });

  it("supports drag-and-drop selection", async () => {
    mockStudentBootstrap();
    render(<App initialPath="/upload" />);

    const dropzone = await screen.findByRole("button", {
      name: /Drag and drop a document here/i
    });
    const pdfFile = new File(["%PDF-1.4\ncontent"], "thesis.pdf", {
      type: "application/pdf"
    });

    fireEvent.dragEnter(dropzone, { dataTransfer: { files: [pdfFile] } });
    expect(dropzone).toHaveClass("is-dragging");

    fireEvent.drop(dropzone, { dataTransfer: { files: [pdfFile] } });
    expect(dropzone).not.toHaveClass("is-dragging");
    expect(screen.getByText("thesis.pdf")).toBeInTheDocument();
  });

  it("rejects invalid file extensions, MIME mismatches, and oversized files", async () => {
    mockStudentBootstrap();
    render(<App initialPath="/upload" />);

    const input = (await screen.findByLabelText(/Document File/i)) as HTMLInputElement;

    const exeFile = new File(["MZ"], "malware.exe", {
      type: "application/octet-stream"
    });
    fireEvent.change(input, { target: { files: [exeFile] } });
    expect(
      screen.getByText(/Unsupported file extension '\.exe'/i)
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Upload & Start Analysis/i })
    ).toBeDisabled();

    const mismatchedFile = new File(["fake"], "report.pdf", {
      type: "image/png"
    });
    fireEvent.change(input, { target: { files: [mismatchedFile] } });
    expect(
      screen.getByText(/File MIME type 'image\/png' does not match/i)
    ).toBeInTheDocument();

    const hugeFile = new File(["abc"], "large.txt", { type: "text/plain" });
    Object.defineProperty(hugeFile, "size", { value: MAX_UPLOAD_BYTES + 1 });
    fireEvent.change(input, { target: { files: [hugeFile] } });
    expect(
      screen.getByText(/exceeds the maximum allowed upload size of 10 MB/i)
    ).toBeInTheDocument();
  });

  it("rejects empty (0-byte) files", async () => {
    mockStudentBootstrap();
    render(<App initialPath="/upload" />);

    const input = (await screen.findByLabelText(/Document File/i)) as HTMLInputElement;
    const emptyFile = new File([], "blank.docx", {
      type: "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    });

    fireEvent.change(input, { target: { files: [emptyFile] } });

    expect(
      screen.getByText(/uploaded file is empty and contains no readable content/i)
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Upload & Start Analysis/i })
    ).toBeDisabled();
  });

  it("displays live upload progress, prevents duplicate submissions, and navigates to /jobs/:jobId on success", async () => {
    const fetchMock = mockStudentBootstrap([
      // POST /documents/doc-123/analyze
      {
        ok: true,
        status: 202,
        text: async () => JSON.stringify(queuedJobResponse)
      },
      // JobStatusPage initial GET /jobs/job-789
      {
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({ ...queuedJobResponse, jobStatus: "COMPLETED", reportId: "rep-1" })
      },
      // JobStatusPage GET /documents/doc-123
      {
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            ...uploadedDocResponse,
            ownerUserId: "s-1",
            authorizedReviewerId: null,
            courseOrContextTag: "CS-401",
            detectedMimeType: "application/pdf",
            extractionMethod: "pdfbox",
            characterCount: 2500,
            retentionExpiresAt: "2027-06-23T10:00:00Z",
            extractedAt: "2026-12-25T10:00:01Z"
          })
      }
    ]);

    const sentHeaders: Record<string, string> = {};
    let capturedXhr!: {
      upload: { onprogress?: (ev: ProgressEvent) => void };
      status: number;
      statusText: string;
      responseText: string;
      onload?: () => void;
    };
    let xhrSendCount = 0;

    class MockXhr {
      withCredentials = false;
      upload: { onprogress?: (ev: ProgressEvent) => void } = {};
      status = 0;
      statusText = "";
      responseText = "";
      onload?: () => void;
      onerror?: () => void;
      open() {}
      setRequestHeader(key: string, value: string) {
        sentHeaders[key] = value;
      }
      send() {
        xhrSendCount++;
        capturedXhr = this;
      }
    }

    globalThis.XMLHttpRequest = MockXhr as unknown as typeof XMLHttpRequest;

    render(<App initialPath="/upload" />);

    const input = (await screen.findByLabelText(/Document File/i)) as HTMLInputElement;
    const validPdf = new File(["%PDF-1.4 sample text"], "essay.pdf", {
      type: "application/pdf"
    });
    fireEvent.change(input, { target: { files: [validPdf] } });
    fireEvent.change(screen.getByLabelText(/Document Title/i), {
      target: { value: "Capstone Draft" }
    });
    fireEvent.change(screen.getByLabelText(/Course or Context Tag/i), {
      target: { value: "CS-401" }
    });

    const submitBtn = screen.getByRole("button", {
      name: /Upload & Start Analysis/i
    });
    fireEvent.click(submitBtn);
    // Attempt immediate second click while upload is in-flight
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(xhrSendCount).toBe(1);
    });
    expect(sentHeaders["X-XSRF-TOKEN"]).toBe("test-xsrf-token");
    expect(sentHeaders["Content-Type"]).toBeUndefined();
    expect(screen.getByText(/Uploading document\.\.\./i)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Uploading\.\.\./i })).toBeDisabled();

    act(() => {
      capturedXhr.upload.onprogress?.({
        lengthComputable: true,
        loaded: 65,
        total: 100
      } as ProgressEvent);
    });
    expect(screen.getByText("65%")).toBeInTheDocument();

    await act(async () => {
      capturedXhr.status = 201;
      capturedXhr.statusText = "Created";
      capturedXhr.responseText = JSON.stringify(uploadedDocResponse);
      capturedXhr.onload?.();
    });

    await waitFor(() => {
      expect(window.location.pathname).toBe("/jobs/job-789");
    });
    expect(
      await screen.findByRole("heading", { name: /^Processing Status$/i })
    ).toBeInTheDocument();

    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringContaining("/documents/doc-123/analyze"),
      expect.objectContaining({ method: "POST", credentials: "include" })
    );
  });

  it("handles server duplicate upload (409), empty corpus (422), and network errors gracefully", async () => {
    const fetchMock = mockStudentBootstrap([
      // Used on second attempt when upload succeeds (201) and /analyze returns 422 ERR_CORPUS_UNAVAILABLE
      {
        ok: false,
        status: 422,
        statusText: "Unprocessable Entity",
        text: async () =>
          JSON.stringify({
            status: 422,
            errorCode: "ERR_CORPUS_UNAVAILABLE",
            message:
              "Plagiarism analysis cannot be started because no enabled reference corpus entries exist."
          })
      }
    ]);
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    let scenario: "network" | "duplicate" | "success" = "network";

    class MockXhr {
      withCredentials = false;
      upload: { onprogress?: (ev: ProgressEvent) => void } = {};
      status = 0;
      statusText = "";
      responseText = "";
      onload?: () => void;
      onerror?: () => void;
      open() {}
      setRequestHeader() {}
      send() {
        if (scenario === "network") {
          this.onerror?.();
        } else if (scenario === "duplicate") {
          this.status = 409;
          this.statusText = "Conflict";
          this.responseText = JSON.stringify({
            status: 409,
            errorCode: "ERR_DUPLICATE_UPLOAD",
            message: "An identical document has already been uploaded by your account.",
            details: { existingDocumentId: "doc-existing-1" }
          });
          this.onload?.();
        } else {
          this.status = 201;
          this.statusText = "Created";
          this.responseText = JSON.stringify(uploadedDocResponse);
          this.onload?.();
        }
      }
    }

    globalThis.XMLHttpRequest = MockXhr as unknown as typeof XMLHttpRequest;

    render(<App initialPath="/upload" />);

    const input = (await screen.findByLabelText(/Document File/i)) as HTMLInputElement;
    const validFile = new File(["academic content"], "paper.txt", {
      type: "text/plain"
    });
    fireEvent.change(input, { target: { files: [validFile] } });

    // 1. Network error
    fireEvent.click(screen.getByRole("button", { name: /Upload & Start Analysis/i }));
    expect(
      await screen.findByText(/Network error while uploading file/i)
    ).toBeInTheDocument();

    // 2. Duplicate 409 error
    scenario = "duplicate";
    fireEvent.click(screen.getByRole("button", { name: /Upload & Start Analysis/i }));
    expect(
      await screen.findByText(/identical document has already been uploaded/i)
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Analyze Existing Document/i })
    ).toBeInTheDocument();

    // 3. Upload 201 succeeds, but /analyze returns 422 empty corpus
    scenario = "success";
    fireEvent.click(screen.getByRole("button", { name: /Upload & Start Analysis/i }));
    expect(
      await screen.findByText(/no enabled reference corpus entries exist/i)
    ).toBeInTheDocument();
    expect(screen.getByText(/Text extraction succeeded/i)).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Retry Analysis/i })
    ).toBeInTheDocument();
  });
});
