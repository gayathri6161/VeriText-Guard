# Functional Requirements — VeriText Guard

**Document ID:** `REQ-FR-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

---

## 1. Core Application Workflow

VeriText Guard implements the following nine-stage end-to-end processing workflow:

```text
[WF-01] User Registration / Login
   │
   ▼
[WF-02] Document Upload (Student or Faculty / Reviewer)
   │
   ▼
[WF-03] File Validation (Format, Size, Integrity, MIME/Signature Check)
   │
   ▼
[WF-04] Text Extraction (Clean Plain Text + Structural Metadata)
   │
   ├──────────────────────────────────────────┐
   ▼                                          ▼
[WF-05] Plagiarism Analysis              [WF-06] AI-Generated Content Assessment
(Similarity vs. Defined Reference Corpus) (Probabilistic Linguistic/Statistical Analysis)
   │                                          │
   └──────────────────┬───────────────────────┘
                      ▼
[WF-07] Results Generation (Merged Metrics, Evidence Snippets, Disclaimers)
   │
   ▼
[WF-08] Combined Report (Downloadable Plagiarism + AI Assessment Report)
   │
   ▼
[WF-09] Analysis History (Role-Scoped Searchable Record & Re-Download)
```

### Workflow Stage Summary

| Stage ID | Stage Name | Primary Actor(s) | Description |
| :--- | :--- | :--- | :--- |
| `WF-01` | User Registration / Login | Student, Faculty / Reviewer, Administrator | Authenticated access enforced by the Spring Boot backend with role-based permissions. |
| `WF-02` | Document Upload | Student, Faculty / Reviewer | Upload academic document via the React web UI or authenticated REST endpoint. |
| `WF-03` | File Validation | System | Verify allowed extensions, MIME types/magic bytes, file size limits, and non-empty readable content. |
| `WF-04` | Text Extraction | System | Extract UTF-8 normalized plain text, word count, character count, and page/section metadata where supported. |
| `WF-05` | Plagiarism Analysis | System | Compare extracted text against the defined, administrator-managed reference corpus using deterministic similarity algorithms. |
| `WF-06` | AI-Generated Content Assessment | System | Evaluate extracted text using probabilistic indicators to estimate AI-generation likelihood and produce contributing signals. |
| `WF-07` | Results Generation | System | Persist structured plagiarism and AI-assessment results, attach mandatory ethical disclaimers, and mark analysis status complete. |
| `WF-08` | Combined Report | Student, Faculty / Reviewer | Generate and allow download of a single Combined Report integrating plagiarism findings, AI-assessment findings, and guidance. |
| `WF-09` | Analysis History | Student, Faculty / Reviewer | Display role-authorized historical analyses with filtering, status viewing, and report re-download. |

---

## 2. Detailed Functional Requirements

### 2.1 Authentication & Account Access (`FR-AUTH`)

| ID | Requirement | Role(s) | Priority | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- |
| `FR-AUTH-01` | **User Registration:** Users shall be able to register an account by providing a unique email/username, full name, password, and requested role (`Student` or `Faculty / Reviewer`). | Student, Faculty / Reviewer | Must | Duplicate email/username is rejected with clear validation errors; password meets complexity policy; password is stored securely hashed (`NFR-SEC-01`). |
| `FR-AUTH-02` | **Faculty Role Governance:** Self-registered `Faculty / Reviewer` accounts shall follow an administrator-configured verification/activation state (e.g., pending admin approval or pre-approved institutional domain rule; see `ASM-03`). | Faculty / Reviewer, Administrator | Must | Unverified faculty requests cannot exercise `ROLE_FACULTY` review privileges until approved/activated. |
| `FR-AUTH-03` | **User Login:** Registered and active users shall authenticate via a login page or auth endpoint to establish an authenticated session. | All | Must | Valid credentials grant access to the role-appropriate dashboard; invalid credentials return a generic authentication failure message; login events are audited. |
| `FR-AUTH-04` | **User Logout:** Authenticated users shall be able to log out, invalidating their active session. | All | Must | After logout, protected pages and API endpoints reject unauthenticated requests (`401`/`302` to login). |
| `FR-AUTH-05` | **Role-Based Route & API Protection:** Every UI route and REST API endpoint shall enforce `ROLE_STUDENT`, `ROLE_FACULTY`, or `ROLE_ADMIN` authorization rules. | All | Must | Unauthorized role access attempts return HTTP `403 Forbidden` (or redirect to access-denied page) and generate an audit log entry. |

---

### 2.2 Document Upload, Validation & Text Extraction (`FR-DOC`)

| ID | Requirement | Role(s) | Priority | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- |
| `FR-DOC-01` | **Document Upload (Student & Faculty):** Both `Student` and `Faculty / Reviewer` users shall be able to upload academic documents through the React web application or REST API, optionally adding a document title and course/context tag. | Student, Faculty / Reviewer | Must | Both roles see the upload workflow, can select a file, and receive a unique `documentId` upon valid submission. |
| `FR-DOC-02` | **File Validation (`WF-03`):** Upon upload, the system shall validate file extension, actual file signature/MIME type, maximum file size (configurable, e.g., default 10 MB), and filename safety before storage or extraction. | System | Must | Unsupported formats (e.g., executables, scripts, oversized files, corrupted archives) are rejected with clear, user-friendly error messages and are not processed. |
| `FR-DOC-03` | **Supported Document Formats:** The system shall support common academic text formats: `.txt`, `.pdf` (text-based), and `.docx` in the MVP. | Student, Faculty / Reviewer | Must | Valid `.txt`, `.pdf`, and `.docx` files proceed to text extraction; scanned/image-only PDFs with no extractable text return a clear diagnostic notice (`FR-ANL-05`). |
| `FR-DOC-04` | **Text Extraction (`WF-04`):** The system shall extract normalized plain text and basic metrics (word count, character count, extraction status) from validated documents. | System | Must | Extracted text preserves paragraph boundaries where possible, normalizes whitespace/encoding to UTF-8, and rejects documents below a configurable minimum word count (e.g., < 50 words) for meaningful analysis. |
| `FR-DOC-05` | **Document Retention & Deletion:** Owners (Students for own docs; Faculty for own uploaded docs) and Administrators (per policy) shall be able to delete uploaded documents and trigger cleanup of associated extracted text/reports. | Student, Faculty / Reviewer, Administrator | Should | Deleted records are purged or tombstoned according to the retention policy (`NFR-PRIV-02`), and deletion is recorded in the audit log. |

---

### 2.3 Document Analysis Pipeline (`FR-ANL`)

| ID | Requirement | Role(s) | Priority | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- |
| `FR-ANL-01` | **Initiate Document Analysis:** Authorized users (`Student` for own documents; `Faculty / Reviewer` for own/authorized documents) shall be able to initiate analysis after upload (either automatically upon upload confirmation or explicitly via an "Analyze Document" action). | Student, Faculty / Reviewer | Must | Initiating analysis creates an `AnalysisJob` record with timestamp, initiating user, and initial status (`PENDING` / `PROCESSING`). |
| `FR-ANL-02` | **Plagiarism Analysis Against Defined Reference Corpus (`WF-05`):** The system shall evaluate extracted document text against the defined, administrator-managed reference corpus (public, synthetic, and explicitly consented documents) to compute overall similarity percentage and identify matching passages/sources. | System | Must | Outputs include overall similarity percentage (`0%–100%`), list of matched reference corpus documents, matched text segments/offsets, and corpus scope notice (explicitly stating comparison is bounded to the indexed reference corpus). |
| `FR-ANL-03` | **AI-Generated Content Assessment (`WF-06`):** The system shall perform probabilistic AI-content assessment on extracted text using measurable linguistic/statistical features (and/or validated probabilistic scoring models within the Java backend) to produce an AI-likelihood score/band and explanatory indicators. | System | Must | Outputs include a probabilistic AI-likelihood score (`0%–100%` or calibrated band such as Low / Moderate / Elevated), per-section/feature indicators where available, and explicit disclaimer that AI detection is probabilistic and not 100% accurate. |
| `FR-ANL-04` | **Results Generation (`WF-07`):** Upon completion of both `WF-05` and `WF-06`, the system shall persist a unified `AnalysisResult` linking plagiarism findings, AI-content assessment findings, processing duration, corpus version/snapshot metadata, and mandatory ethical disclaimers. | System | Must | Both plagiarism and AI-content results are persisted atomically; job status transitions to `COMPLETED`. |
| `FR-ANL-05` | **Analysis Error & Partial Failure Handling:** If text extraction fails (e.g., encrypted or image-only PDF) or an analysis module encounters an error, the system shall record a `FAILED` (or `PARTIAL` if explicitly configured) status with a safe diagnostic code and user-facing guidance. | System | Must | Failures do not crash the application; failure details are visible to the user (sanitized) and to Administrators in processing operation logs. |
| `FR-ANL-06` | **Human Review & Decision-Support Notice:** Every generated result and report shall include a prominent notice requiring human review before any consequential academic decision. | System | Must | UI result views and downloaded reports visibly render the human-review requirement and probabilistic limitation statement. |

---

### 2.4 Results Viewing, Combined Reporting & Analysis History (`FR-RPT`)

| ID | Requirement | Role(s) | Priority | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- |
| `FR-RPT-01` | **View Analysis Results:** Authorized users shall view an on-screen Analysis Results page displaying document metadata, plagiarism similarity breakdown (with highlighted/listed corpus matches), probabilistic AI-content likelihood and signals, and ethical disclaimers. | Student, Faculty / Reviewer | Must | Student can view only their own results; Faculty can view results for their own uploads and authorized review submissions. |
| `FR-RPT-02` | **Generate & Download Combined Report (`WF-08`):** Authorized users shall be able to download a single **Combined Report** (e.g., printable HTML/PDF or structured downloadable report—final export format confirmed in Step 2) containing both plagiarism analysis and AI-content assessment results. | Student, Faculty / Reviewer | Must | Downloaded file includes: Report ID, timestamp, document title/hash, uploader role/identifier (per privacy policy), plagiarism score & matched corpus references, AI-content probabilistic score & contributing indicators, corpus scope statement, and human-review disclaimer. |
| `FR-RPT-03` | **Student Analysis History (`WF-09`):** Students shall view a paginated, filterable table of their own past document uploads and analyses (date, title, status, similarity summary, AI-likelihood summary, and actions to view/download). | Student | Must | Query strictly filters by `ownerUserId = currentUser.id`; student cannot enumerate or view other users' analyses. |
| `FR-RPT-04` | **Faculty / Reviewer Authorized Analysis History (`WF-09`):** Faculty / Reviewers shall view a paginated, filterable history of documents they uploaded as well as documents explicitly shared with or assigned to their review scope (e.g., via course/review assignment or explicit student share action). | Faculty / Reviewer | Must | Query enforces authorization scope; unauthorized student private self-checks remain hidden from faculty. |

---

### 2.5 Administrator Governance, Monitoring & Configuration (`FR-ADM`)

| ID | Requirement | Role(s) | Priority | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- |
| `FR-ADM-01` | **Manage User Accounts:** Administrators shall list, search, create, activate, deactivate, and update roles (`Student`, `Faculty / Reviewer`, `Administrator`) for user accounts, including approving pending Faculty accounts. | Administrator | Must | Account status changes take effect immediately on subsequent requests/logins and are recorded in the audit log; admins cannot accidentally delete/lock out the sole active admin account. |
| `FR-ADM-02` | **Monitor System Activities:** Administrators shall view an operational dashboard summarizing total users, active users, documents uploaded, analyses completed/failed, and recent system activity events. | Administrator | Must | Dashboard loads aggregated metrics accurately from PostgreSQL without exposing raw private document contents unnecessarily. |
| `FR-ADM-03` | **View Audit Logs:** Administrators shall search and filter chronological audit logs (timestamp, actor ID/role, action type, target resource ID, outcome, source IP/session reference). | Administrator | Must | Audit entries are generated for authentication, role changes, uploads, analysis runs, report downloads, deletions, and config updates; logs are read-only via the UI/API. |
| `FR-ADM-04` | **Manage Application Configurations:** Administrators shall view and update runtime application settings such as max upload size (MB), allowed extensions, minimum word count, similarity highlight threshold, AI-likelihood display bands, and data retention period (days). | Administrator | Must | Configuration changes are validated (e.g., positive numeric bounds), persisted in PostgreSQL, audited, and applied to subsequent operations. |
| `FR-ADM-05` | **Monitor Processing Operations:** Administrators shall view active, queued, completed, and failed document processing/analysis jobs, including execution duration and failure reasons. | Administrator | Must | Admins can filter jobs by status (`PENDING`, `PROCESSING`, `COMPLETED`, `FAILED`) and date range to diagnose bottlenecks or extraction failures. |
| `FR-ADM-06` | **Manage Reference Corpus:** Administrators shall upload, index, enable/disable, and remove approved reference documents (public, synthetic, or explicitly consented) in the plagiarism reference corpus. | Administrator | Must | Corpus items include source metadata (title, license/consent classification, added date); only enabled corpus entries are included in `WF-05` analysis. |

---

### 2.6 REST APIs & Client-Server Contract (`FR-API`)

| ID | Requirement | Role(s) | Priority | Acceptance Criteria |
| :--- | :--- | :--- | :---: | :--- |
| `FR-API-01` | **RESTful API Endpoints:** Core capabilities (auth, document upload, analysis trigger/status, results retrieval, combined report download, history, and admin operations) shall be exposed via structured JSON/HTTP REST endpoints in Spring Boot. | All (Role-Scoped) | Must | Endpoints follow consistent REST conventions, return standard HTTP status codes (`200`, `201`, `400`, `401`, `403`, `404`, `413`, `422`, `500`), and return structured JSON error payloads. |
| `FR-API-02` | **REST API Contract Consistency:** All REST API endpoints shared between the React frontend and Spring Boot backend shall follow a documented, versioned contract defining paths, HTTP methods, request/response JSON schemas, authentication requirements, and error codes. | Development / Evaluators / Admin | Must | Frontend API client calls and backend REST controllers conform strictly to the documented endpoint specifications. |

---

## 3. Requirements Traceability to Core Workflow

| Workflow Stage | Linked Functional Requirements |
| :--- | :--- |
| `WF-01` User Registration / Login | `FR-AUTH-01`, `FR-AUTH-02`, `FR-AUTH-03`, `FR-AUTH-04`, `FR-AUTH-05` |
| `WF-02` Document Upload | `FR-DOC-01`, `FR-API-01` |
| `WF-03` File Validation | `FR-DOC-02`, `FR-DOC-03` |
| `WF-04` Text Extraction | `FR-DOC-04`, `FR-ANL-05` |
| `WF-05` Plagiarism Analysis | `FR-ANL-01`, `FR-ANL-02`, `FR-ADM-06` |
| `WF-06` AI-Generated Content Assessment | `FR-ANL-01`, `FR-ANL-03` |
| `WF-07` Results Generation | `FR-ANL-04`, `FR-ANL-05`, `FR-ANL-06` |
| `WF-08` Combined Report | `FR-RPT-01`, `FR-RPT-02` |
| `WF-09` Analysis History | `FR-RPT-03`, `FR-RPT-04`, `FR-DOC-05` |
| Cross-Cutting Admin & Governance | `FR-ADM-01` to `FR-ADM-06`, `FR-API-02` |
