# End-to-End Workflow Diagrams — VeriText Guard

**Document ID:** `DES-WF-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Aligned Workflows:** `WF-01`–`WF-09`, `DAT-VAL-001`

---

## A. Registration & Login Workflow (`WF-01`)

### A.1 Registration & Role Verification Flow

```mermaid
sequenceDiagram
    actor U as User (Student / Faculty)
    participant FE as React Frontend
    participant API as Spring Boot Auth API
    participant DB as PostgreSQL
    participant AUD as Audit Service

    U->>FE: Submit registration (email, fullName, password, requestedRole)
    FE->>API: POST /api/v1/auth/register
    API->>API: Validate fields & password policy
    API->>DB: Check email uniqueness
    alt Email already exists
        API-->>FE: 409 Conflict (ERR_EMAIL_EXISTS)
    else Email unique
        API->>API: Hash password (BCrypt)
        alt requestedRole = ROLE_STUDENT
            API->>DB: Save User (account_status = ACTIVE)
            API->>AUD: Record USER_REGISTERED (SUCCESS)
            API-->>FE: 201 Created (Account active; proceed to login)
        else requestedRole = ROLE_FACULTY
            API->>DB: Save User (account_status = PENDING_APPROVAL)
            API->>AUD: Record FACULTY_REGISTRATION_PENDING
            API-->>FE: 202 Accepted / 201 Created (Pending Admin approval)
        end
    end
```

### A.2 Login & Dashboard Routing Flow

```mermaid
sequenceDiagram
    actor U as User
    participant FE as React Frontend
    participant API as Spring Boot Auth API
    participant DB as PostgreSQL
    participant AUD as Audit Service

    U->>FE: Enter email & password
    FE->>API: POST /api/v1/auth/login
    API->>DB: Lookup User & Role by lowercase email
    API->>API: Verify BCrypt password & check account_status
    alt Invalid credentials
        API->>AUD: Record LOGIN_FAILED
        API-->>FE: 401 Unauthorized (Generic invalid credentials message)
    else Account is PENDING_APPROVAL or DEACTIVATED
        API->>AUD: Record LOGIN_DENIED
        API-->>FE: 403 Forbidden (Account inactive or awaiting approval)
    else Valid ACTIVE account
        API->>AUD: Record LOGIN_SUCCESS
        API-->>FE: 200 OK (User profile + active role + HttpOnly session cookie)
        FE->>FE: Route to role dashboard (Student / Faculty / Admin)
    end
```

---

## B. Document Upload & Dual Analysis Workflow (`WF-02`–`WF-09`)

```mermaid
flowchart TD
    S(["Start: Authenticated Student or Faculty"]) --> UP["1. Upload Document via React UI (POST /api/v1/documents)"]
    UP --> VAL{"2. File Validation: Ext, MIME/Magic, Size <= 10 MB, Safe Name"}
    VAL -- Fail --> E1["Return 400 / 413 / 415 Error"]
    VAL -- Pass --> HASH["3. Compute SHA-256 Checksum & Check Same-User Duplicates"]
    HASH -- Duplicate Found --> E2["Return 409 Conflict (ERR_DUPLICATE_UPLOAD + existingDocumentId)"]
    HASH -- Unique --> STORE["4. Store Binary with UUID Key & Persist UploadedDocument + Metadata"]
    STORE --> EXT["5. Text Extraction: UTF-8 Plain Text + Word Count >= 50"]
    EXT -- Fail --> E3["Persist EXTRACTION_FAILED & Return 422 Diagnostic"]
    EXT -- Pass --> JOB["6. Create ProcessingJob (PENDING -> PROCESSING)"]
    JOB --> PLAG["7a. Plagiarism Analysis vs. Enabled Reference Corpus"]
    JOB --> AI["7b. Probabilistic AI-Content Assessment"]
    PLAG --> RES["8. Persist PlagiarismResult + PlagiarismMatch"]
    AI --> RES2["8. Persist AiAssessmentResult + Disclaimers"]
    RES --> RPT["9. Compile CombinedReport (Both Assessments + Disclaimers)"]
    RES2 --> RPT
    RPT --> DONE["10. Job Status = COMPLETED; Display Report & Store in Analysis History"]
```

### Step-by-Step Explanation
1. **Upload (`WF-02`):** Either a Student or Faculty / Reviewer submits a file with optional title and course/context tag.
2. **File Validation (`WF-03`):** Server verifies extension (`.txt`, `.pdf`, `.docx`), magic-byte MIME match, non-empty size `≤ 10 MB`, and safe filename (`≤ 255` chars, no path traversal).
3. **Duplicate SHA-256 Check:** Server computes `sha256_checksum`. If an identical file already exists for the same user within the active retention window, the backend returns **`409 Conflict`** with `existingDocumentId` (Selected MVP Behavior; explicit re-analysis is reserved as a separate future action).
4. **Secure Storage & Metadata:** Raw bytes are saved outside web root under a UUID path; `UploadedDocument` and `DocumentMetadata` are persisted.
5. **Text Extraction (`WF-04`):** Normalized UTF-8 text and `word_count` are persisted in `TextExtractionRecord`; texts under `50` words or image-only PDFs fail cleanly (`422`).
6. **Processing Job Creation:** `ProcessingJob` tracks `PENDING → PROCESSING` using **Spring Boot asynchronous background execution** with React UI status polling (`ASM-08`).
7. **Dual Analysis (`WF-05` & `WF-06`):** Plagiarism analysis compares text solely against enabled `DatasetProvenance` entries; AI-content assessment computes probabilistic likelihood and signal breakdown in Java.
8. **Combined Report Generation (`WF-07`–`WF-08`):** Atomically persists `PlagiarismResult`, `PlagiarismMatch`, `AiAssessmentResult`, and `CombinedReport` including mandatory corpus-scope and human-review notices.
9. **Result Display & History (`WF-09`):** React displays the Combined Report and downloadable artifact; the record immediately appears in role-scoped Analysis History.

---

## C. Failure Handling & Recovery Flows

```mermaid
flowchart LR
    REQ["Upload / Analysis Request"] --> F1{"Unsupported Type or MIME Mismatch?"}
    F1 -- Yes --> R1["415 ERR_UNSUPPORTED_FILE_TYPE / ERR_MIME_SIGNATURE_MISMATCH: Prompt user to upload .txt, text .pdf, or .docx"]
    F1 -- No --> F2{"Empty File (0 bytes / whitespace)?"}
    F2 -- Yes --> R2["400 ERR_EMPTY_FILE: Prompt user to select a non-empty file"]
    F2 -- No --> F3{"Duplicate SHA-256 for Same User?"}
    F3 -- Yes --> R3["409 Conflict ERR_DUPLICATE_UPLOAD: Return existingDocumentId & link to existing record"]
    F3 -- No --> F4{"Corrupted / Encrypted / No Text / < 50 Words?"}
    F4 -- Yes --> R4["422 ERR_CORRUPTED_OR_ENCRYPTED_FILE / ERR_NO_EXTRACTABLE_TEXT / ERR_TEXT_BELOW_MIN_WORDS: Record EXTRACTION_FAILED; guide user"]
    F4 -- No --> F5{"Runtime Error During Plagiarism or AI Engine?"}
    F5 -- Yes --> R5["Mark ProcessingJob FAILED with failure_code; log AuditEvent; keep app & other jobs healthy"]
```

### Failure Handling & Recovery Matrix

| Failure Scenario | Stage | Status Code / State | User Experience & Recovery Action | Audit / Ops Impact |
| :--- | :---: | :--- | :--- | :--- |
| **Unsupported File Format / Spoofed MIME** | `WF-03` | `415 Unsupported Media Type` | File is rejected before storage; React shows allowed formats (`.txt`, `.pdf`, `.docx`). | Logged if repeated/suspicious (`VALIDATION_FAILED`). |
| **Empty Document (`0` bytes or blank)** | `WF-03` | `400 Bad Request` | Rejected immediately; prompts user to choose a populated file. | No orphan job created. |
| **Oversized File (`> 10 MB`) or Bad Filename** | `WF-03` | `413` / `400` | Rejected before disk persistence with configured limit shown. | Safe diagnostics returned. |
| **Duplicate Upload (Same User + SHA-256)** | `WF-03` | `409 Conflict` | Returns `existingDocumentId`; UI offers direct link to view existing document/report instead of re-uploading. | Prevents redundant storage & duplicate entries. |
| **Corrupted / Encrypted / Image-Only PDF / `< 50` Words** | `WF-04` | `422 Unprocessable Entity` (`EXTRACTION_FAILED`) | Specific diagnostic message (`ERR_NO_EXTRACTABLE_TEXT`, `ERR_TEXT_BELOW_MIN_WORDS`, etc.); binary cleanup or safe failed state. | Visible in Admin job monitor if job created. |
| **Analysis Processing Failure** | `WF-05`/`WF-06` | `ProcessingJob = FAILED` (`500` or polling `FAILED`) | Transaction rolls back partial result writes; user sees sanitized failure code and retry/upload guidance; other users unaffected (`NFR-REL-03`). | Admin monitors `failure_code` & duration in Processing Operations console. |
