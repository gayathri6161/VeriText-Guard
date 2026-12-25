export const MAX_UPLOAD_BYTES = 10_485_760; // 10 MB (10 MiB) matching app.upload.max-bytes default
export const MAX_FILENAME_LENGTH = 255;
export const MAX_DOCUMENT_TITLE_LENGTH = 200;
export const MAX_CONTEXT_TAG_LENGTH = 80;

export const ALLOWED_EXTENSIONS = ["txt", "pdf", "docx"] as const;
export type AllowedExtension = (typeof ALLOWED_EXTENSIONS)[number];

export const ACCEPT_FILE_ATTRIBUTE =
  ".txt,.pdf,.docx,text/plain,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document";

const EXPECTED_MIME_BY_EXTENSION: Record<AllowedExtension, string> = {
  txt: "text/plain",
  pdf: "application/pdf",
  docx: "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
};

const WINDOWS_RESERVED_BASENAMES = new Set([
  "CON",
  "PRN",
  "AUX",
  "NUL",
  "COM1",
  "COM2",
  "COM3",
  "COM4",
  "COM5",
  "COM6",
  "COM7",
  "COM8",
  "COM9",
  "LPT1",
  "LPT2",
  "LPT3",
  "LPT4",
  "LPT5",
  "LPT6",
  "LPT7",
  "LPT8",
  "LPT9"
]);

export function formatFileSize(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes < 0) {
    return "0 B";
  }
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function normalizeMimeType(mime: string): string {
  return mime.split(";")[0].trim().toLowerCase();
}

export function validateFilename(rawFilename: string): string | null {
  const trimmed = rawFilename.trim();
  if (!trimmed) {
    return "Original filename is required.";
  }
  if (trimmed.length > MAX_FILENAME_LENGTH) {
    return `Filename exceeds maximum allowed length of ${MAX_FILENAME_LENGTH} characters.`;
  }
  if (
    trimmed.includes("..") ||
    trimmed.includes("/") ||
    trimmed.includes("\\") ||
    trimmed.includes("\0")
  ) {
    return "Filename contains forbidden path traversal or separator characters.";
  }
  for (let i = 0; i < trimmed.length; i++) {
    const code = trimmed.charCodeAt(i);
    const ch = trimmed[i];
    if (code < 0x20 || code === 0x7f || '<>:"|?*'.includes(ch)) {
      return "Filename contains invalid control or reserved characters.";
    }
  }
  const dotIndex = trimmed.lastIndexOf(".");
  const baseName = (dotIndex > 0 ? trimmed.slice(0, dotIndex) : trimmed).toUpperCase();
  if (WINDOWS_RESERVED_BASENAMES.has(baseName)) {
    return "Filename uses a reserved operating-system identifier.";
  }
  return null;
}

export function validateUploadFile(file: File | null | undefined): string | null {
  if (!file) {
    return "Please select a document to upload.";
  }

  const filenameError = validateFilename(file.name);
  if (filenameError) {
    return filenameError;
  }

  const trimmedName = file.name.trim();
  const lastDot = trimmedName.lastIndexOf(".");
  if (lastDot <= 0 || lastDot === trimmedName.length - 1) {
    return "Only .txt, .pdf, and .docx files are supported.";
  }

  const ext = trimmedName.slice(lastDot + 1).toLowerCase();
  if (ext !== "txt" && ext !== "pdf" && ext !== "docx") {
    return `Unsupported file extension '.${ext}'. Only .txt, .pdf, and .docx files are supported.`;
  }

  const normalizedMime = file.type ? normalizeMimeType(file.type) : "";
  if (normalizedMime) {
    const expectedMime = EXPECTED_MIME_BY_EXTENSION[ext];
    if (normalizedMime !== expectedMime) {
      return `File MIME type '${normalizedMime}' does not match expected type for '.${ext}' files.`;
    }
  }

  if (file.size === 0) {
    return "The uploaded file is empty and contains no readable content.";
  }

  if (file.size > MAX_UPLOAD_BYTES) {
    return `File exceeds the maximum allowed upload size of 10 MB (${MAX_UPLOAD_BYTES.toLocaleString()} bytes).`;
  }

  return null;
}

export function validateUploadMetadata(
  documentTitle: string,
  courseOrContextTag: string
): string | null {
  if (documentTitle.trim().length > MAX_DOCUMENT_TITLE_LENGTH) {
    return `Document title cannot exceed ${MAX_DOCUMENT_TITLE_LENGTH} characters.`;
  }
  if (courseOrContextTag.trim().length > MAX_CONTEXT_TAG_LENGTH) {
    return `Course or context tag cannot exceed ${MAX_CONTEXT_TAG_LENGTH} characters.`;
  }
  return null;
}
