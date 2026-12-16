# Document Upload & Validation Rules — VeriText Guard

**Document ID:** `DAT-VAL-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 3 – Data Collection & Data Dictionary  
**Status:** Draft Aligned with Step 1 MVP (`FR-DOC-02`–`04`, `NFR-SEC-03`)

> [!NOTE]
> **Baseline, Selected MVP & Configurable Rules:** Limits established in Step 1 (`.txt`, `.pdf`, `.docx`; configurable `10 MB` default upload cap per `FR-DOC-02`; `50`-word minimum extractable text) are marked **Step 1 Baseline**. Duplicate upload rejection (`HTTP 409 Conflict`) is marked **Selected MVP Behavior**. The `255`-character original filename cap is marked **Proposed — Requires Approval**, and any upper word/page limit remains **Configurable — Pending Performance & Security Testing** (no unapproved numeric upper bound is invented).

---

## 1. Input Validation Rules Summary

| Rule Category | Rule Specification | Status | HTTP Code | Error Code |
| :--- | :--- | :--- | :---: | :--- |
| **Accepted File Types** | Only `.txt` (`text/plain`), text-based `.pdf` (`application/pdf`), and `.docx` (`application/vnd.openxmlformats-officedocument.wordprocessingml.document`) are accepted in MVP (`FR-DOC-03`). | **Step 1 Baseline** | `415` | `ERR_UNSUPPORTED_FILE_TYPE` |
| **MIME & Magic-Byte Signature Check** | Extension must match actual file magic bytes (`%PDF-` for PDF; `PK\x03\x04` OOXML ZIP structure with `[Content_Types].xml` and `word/document.xml` for DOCX; valid UTF-8/ASCII text without binary control bytes for `.txt`). | **Step 1 Baseline** (`FR-DOC-02`, `NFR-SEC-03`) | `415` | `ERR_MIME_SIGNATURE_MISMATCH` |
| **Maximum Upload Size** | Configurable max size; default **`10 MB` (`10,485,760 bytes`)** per file (`FR-DOC-02`). | **Step 1 Baseline (Configurable)** | `413` | `ERR_FILE_TOO_LARGE` |
| **Empty Files** | `0-byte` files or files containing solely whitespace/line breaks are rejected prior to analysis. | **Step 1 Baseline** | `400` | `ERR_EMPTY_FILE` |
| **Corrupted / Encrypted Documents** | Malformed ZIP/XML structures, truncated PDFs, or password-protected/encrypted documents fail gracefully without crashing the server (`FR-ANL-05`). | **Step 1 Baseline** | `422` | `ERR_CORRUPTED_OR_ENCRYPTED_FILE` |
| **Duplicate Uploads** | Server computes `sha256_checksum`. If the same user uploads an identical byte-for-byte file within an active retention window, the system returns **HTTP 409 Conflict** indicating that the document already exists (with the existing `documentId`). Explicit re-analysis may be considered as a separate future action. | **Selected MVP Behavior** | `409` | `ERR_DUPLICATE_UPLOAD` |
| **Invalid Filenames** | Reject or sanitize filenames containing path traversal (`../`, `..\`), null bytes (`\0`), OS-reserved names, or control characters; internal storage always uses a UUID-generated key (`NFR-SEC-03`). Proposed original filename limit: **255 characters**. | **Step 1 Baseline** *(255-char limit Proposed)* | `400` | `ERR_INVALID_FILENAME` |
| **Text Extraction Failure (No Text Layer)** | Image-only / scanned PDFs yielding zero extractable text characters fail extraction with a diagnostic notice explaining that OCR is not supported in MVP (`FR-DOC-03`, `LIM-04`). | **Step 1 Baseline** | `422` | `ERR_NO_EXTRACTABLE_TEXT` |
| **Minimum Useful Text Length** | Extracted normalized plain text must contain at least **`50 words`** (configurable by Administrator) to run plagiarism and AI-content assessment (`FR-DOC-04`, `ASM-03`). | **Step 1 Baseline (Configurable)** | `422` | `ERR_TEXT_BELOW_MIN_WORDS` |
| **Maximum Document Word/Page Guard** | Configurable upper word/page safety bound against parser-bomb or abnormally dense payloads; exact upper threshold is **not fixed in Step 3** and will be evaluated during future performance and security testing. | **Configurable — Pending Performance & Security Testing** | `422` | `ERR_DOCUMENT_TOO_LONG` |

---

## 2. File Validation & Processing Status Lifecycle

Every uploaded document progresses deterministically through validation (`WF-03`), text extraction (`WF-04`), and analysis (`WF-05`–`WF-07`):

```text
[UPLOADED]
   │
   ▼  (Extension, Size, Filename, Magic-Byte Checks)
[VALIDATING] ──(Fail)──► [VALIDATION_FAILED]  (400 / 413 / 415)
   │
   ▼  (Pass)
[VALIDATED]
   │
   ▼  (Plain-Text Extraction & Word Count Check)
[EXTRACTING] ──(Fail)──► [EXTRACTION_FAILED]  (422: Corrupted / No Text / < 50 words)
   │
   ▼  (Pass)
[EXTRACTED] ──► ProcessingJob [PENDING] ──► [PROCESSING] ──┬──► [COMPLETED]
                                                          └──► [FAILED]
```

---

## 3. Concrete Validation Examples & Expected Error Responses

All API validation errors return a consistent JSON structure without exposing stack traces (`NFR-REL-01`, `FR-API-01`).

### Example 1: Disguised Executable Renamed to `.pdf`
- **Input:** `malware_payload.pdf` (header bytes `MZ...` instead of `%PDF-`)
- **HTTP Status:** `415 Unsupported Media Type`
- **Expected Error Response:**
```json
{
  "errorCode": "ERR_MIME_SIGNATURE_MISMATCH",
  "message": "Uploaded file content does not match a valid PDF document.",
  "field": "file"
}
```

### Example 2: Oversized File (`14.2 MB`)
- **Input:** `thesis_appendix.pdf` (`14.2 MB` when configured limit is `10 MB`)
- **HTTP Status:** `413 Payload Too Large`
- **Expected Error Response:**
```json
{
  "errorCode": "ERR_FILE_TOO_LARGE",
  "message": "File exceeds the maximum allowed upload size of 10 MB.",
  "maxAllowedBytes": 10485760
}
```

### Example 3: Empty File (`0 bytes`)
- **Input:** `blank_notes.txt` (`0 bytes`)
- **HTTP Status:** `400 Bad Request`
- **Expected Error Response:**
```json
{
  "errorCode": "ERR_EMPTY_FILE",
  "message": "The uploaded file is empty and contains no readable content."
}
```

### Example 4: Scanned Image-Only PDF
- **Input:** `scanned_handout.pdf` (valid PDF container, `0` extractable text characters)
- **HTTP Status:** `422 Unprocessable Entity`
- **Expected Error Response:**
```json
{
  "errorCode": "ERR_NO_EXTRACTABLE_TEXT",
  "message": "No selectable text could be extracted from this PDF. Scanned or image-only PDFs are not supported in the MVP."
}
```

### Example 5: Document Below Minimum Useful Word Count
- **Input:** `short_draft.txt` (`24` words extracted)
- **HTTP Status:** `422 Unprocessable Entity`
- **Expected Error Response:**
```json
{
  "errorCode": "ERR_TEXT_BELOW_MIN_WORDS",
  "message": "Extracted text contains 24 words, which is below the minimum 50 words required for analysis.",
  "wordCount": 24,
  "minimumWordCount": 50
}
```

### Example 6: Path Traversal Filename
- **Input:** `../../etc/passwd.txt`
- **HTTP Status:** `400 Bad Request`
- **Expected Error Response:**
```json
{
  "errorCode": "ERR_INVALID_FILENAME",
  "message": "The uploaded filename contains invalid path characters. Please rename the file and try again."
}
```

### Example 7: Duplicate Document Upload (Same User, Identical SHA-256)
- **Input:** `ethics_essay.docx` (same `sha256_checksum` already uploaded by the same user within active retention)
- **HTTP Status:** `409 Conflict`
- **Expected Error Response:**
```json
{
  "errorCode": "ERR_DUPLICATE_UPLOAD",
  "message": "This document already exists in your uploads.",
  "existingDocumentId": "d4e5f6a7-0000-4000-8000-000000000001"
}
```
