# System Architecture Design — VeriText Guard

**Document ID:** `DES-ARC-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Approved Stack:** React (`TypeScript`) · Java / Spring Boot (`REST APIs`) · PostgreSQL · Playwright & Jest · Docker

> [!NOTE]
> **Architecture & Finalized Decisions:** This document defines the logical component architecture and finalized MVP design choices (`ASM-04`–`ASM-11`, `VAL-01`, `VAL-02`) derived from Steps 1–3. Only the numeric threshold for the configurable upper word/page guard (`VAL-02`) remains deferred to future performance and security testing.

---

## 1. High-Level Architectural Overview

VeriText Guard follows a **decoupled client-server, layered monolithic backend architecture** packaged in **Docker** containers:

1. **Presentation Tier (SPA Container):** A **React (`TypeScript`)** single-page application communicating exclusively with the backend over versioned `/api/v1/` JSON/multipart REST APIs using `HttpOnly` cookie-based authentication with CSRF protection (`ASM-07`, `ASM-11`).
2. **Application & Analysis Tier (Backend Container):** A **Java / Spring Boot** REST service organized into cohesive modules for authentication/RBAC, document validation, text extraction, corpus-bounded plagiarism analysis, probabilistic AI-content assessment, combined report generation, and admin/audit governance.
3. **Persistence & Storage Tier:** A **PostgreSQL** relational database storing structured metadata, extracted text, reference corpus entries, job states, analysis results, user feedback, and audit events, paired with isolated non-executable file storage for raw uploaded documents.

---

## 2. Logical System Architecture Diagram

```mermaid
flowchart LR
    U["Users (Student, Faculty/Reviewer, Administrator)"] -->|"HTTPS / Browser"| FE["1. React Frontend (JS / TS)"]
    FE -->|"REST APIs (/api/v1/*) + JSON / Multipart"| BE["2. Java Spring Boot Backend"]

    subgraph Backend["Spring Boot Modular Backend"]
        AUTH["3. Auth & Role Management"]
        UP["4. Document Upload & Validation"]
        EXT["6. Text Extraction"]
        PLAG["7. Plagiarism Analysis"]
        AI["8. AI-Content Assessment"]
        RPT["9. Combined Report Generation"]
        ADM["11. Audit & Administration"]
    end

    BE --> AUTH
    BE --> UP
    BE --> ADM
    UP -->|"UUID Storage Key"| FS["5. Secure Document Storage"]
    UP -->|"Validated File"| EXT
    EXT -->|"UTF-8 Plain Text"| PLAG
    EXT -->|"UTF-8 Plain Text"| AI
    PLAG -->|"Similarity & Matches"| RPT
    AI -->|"Probabilistic Score & Signals"| RPT

    AUTH --> DB[("10. PostgreSQL Database")]
    UP --> DB
    EXT --> DB
    PLAG --> DB
    AI --> DB
    RPT --> DB
    ADM --> DB
```

---

## 3. Logical Components & Responsibilities

### 3.1 React Frontend
- **Responsibilities:** Renders role-aware views (Landing, Registration, Login, Student/Faculty/Admin Dashboards, Upload, Processing Status, Combined Report, Analysis History, User Management, Audit Logs). Performs client-side UX pre-checks (extension/size hints), displays loading/empty/error/success states, and renders mandatory corpus-scope and human-review warnings.
- **Interactions:** Calls `/api/v1/` REST endpoints via a centralized API client; never accesses PostgreSQL or file storage directly.

### 3.2 Java Spring Boot Backend
- **Responsibilities:** Hosts the `/api/v1/` REST controllers, request/response serialization, global exception handling (sanitized JSON error responses with `requestId`), transactional orchestration, and lifecycle coordination across all backend modules.
- **Interactions:** Routes validated requests from the React frontend through authentication/RBAC filters into business services and persistence repositories.

### 3.3 Authentication & Role-Management Component
- **Responsibilities:** Handles user registration (`ROLE_STUDENT`, `ROLE_FACULTY`), credential verification using adaptive BCrypt password hashing (`NFR-SEC-01`), login/logout flows, faculty `PENDING_APPROVAL` governance (`ASM-04`), and RBAC + object-level ownership enforcement (`NFR-SEC-02`).
- **Interactions:** Validates credentials against `User` and `Role` records in PostgreSQL; emits authentication and access-denied events to the Audit component.

### 3.4 Document Upload & Validation Component (`WF-02`–`WF-03`)
- **Responsibilities:** Accepts multipart uploads from both Students and Faculty/Reviewers (`FR-DOC-01`); verifies allowed extensions (`.txt`, `.pdf`, `.docx`), magic-byte MIME signatures, maximum file size (`10 MB` configurable default), filename safety (`255`-char proposed cap, no traversal), non-empty content, and duplicate SHA-256 checksums per user (returning `HTTP 409 Conflict` per Step 3 decision).
- **Interactions:** Writes validated raw binaries to Secure Document Storage, records `UploadedDocument` and `DocumentMetadata` in PostgreSQL, and triggers Text Extraction / `ProcessingJob`.

### 3.5 Secure Document Storage
- **Responsibilities:** Stores uploaded raw files (and optionally cached report artifacts) outside web-accessible static directories under UUID-derived `storage_key` paths (`uploads/YYYY/MM/<uuid>.<ext>`), preventing path traversal and direct execution (`NFR-SEC-03`). Supports purge on owner deletion or `180`-day retention expiry (`NFR-PRIV-02`).
- **Interactions:** Accessed solely by the Upload/Validation, Text Extraction, Combined Report, and Retention Purge services in the backend.

### 3.6 Text Extraction Component (`WF-04`)
- **Responsibilities:** Extracts UTF-8 normalized plain text from validated `.txt`, text-based `.pdf`, and `.docx` files using hardened parsers (protecting against XXE/zip-bombs/encrypted payloads). Computes `word_count` and `character_count`, rejecting image-only PDFs (`ERR_NO_EXTRACTABLE_TEXT`) or texts below `50` words (`ERR_TEXT_BELOW_MIN_WORDS`).
- **Interactions:** Persists `TextExtractionRecord` in PostgreSQL and feeds normalized plain text to the Plagiarism Analysis and AI-Content Assessment components.

### 3.7 Plagiarism Analysis Component (`WF-05`)
- **Responsibilities:** Computes deterministic textual similarity (e.g., n-gram/shingling and TF-IDF/cosine scoring) strictly against **enabled** `DatasetProvenance` entries in PostgreSQL. Identifies matching passages, character offsets, and source provenance, attaching the mandatory corpus-scope disclaimer (`FR-ANL-02`).
- **Interactions:** Reads normalized text (`TextExtractionRecord`) and active corpus items (`DatasetProvenance`); writes `PlagiarismResult` and child `PlagiarismMatch` records.

### 3.8 AI-Generated Content Assessment Component (`WF-06`)
- **Responsibilities:** Evaluates extracted plain text in Java using a transparent, explainable statistical/stylometric baseline (`ASM-09`) to produce an `ai_likelihood_score` (`0–100%`), `likelihood_band` (`LOW`, `MODERATE`, `ELEVATED`), structured `signal_breakdown`, and mandatory non-deterministic disclaimer (`FR-ANL-03`, `NFR-PRIV-04`). Clearly communicates methodological limitations without claiming definitive authorship detection or guaranteed accuracy. Designed behind a clean internal interface so the assessment engine remains replaceable in future iterations.
- **Interactions:** Reads normalized text (`TextExtractionRecord`); writes `AiAssessmentResult` to PostgreSQL.

### 3.9 Combined Report Generation Component (`WF-07`–`WF-08`)
- **Responsibilities:** Aggregates `DocumentMetadata`, `ProcessingJob`, `PlagiarismResult` + `PlagiarismMatch`, `AiAssessmentResult`, analysis timestamp, corpus scope notice, and mandatory human-review warning into a unified `CombinedReport` entity. Generates a **PDF** as the primary downloadable report format while preserving structured internal JSON/relational data for UI display and future integrations (`ASM-06`).
- **Interactions:** Reads results from PostgreSQL, stores/retrieves `CombinedReport` metadata (and optional cached report file), and serves report data to the React UI or file download endpoint.

### 3.10 PostgreSQL Database
- **Responsibilities:** Central ACID-compliant relational store for all 13 logical entities (`Role`, `User`, `UploadedDocument`, `DocumentMetadata`, `TextExtractionRecord`, `ProcessingJob`, `PlagiarismResult`, `PlagiarismMatch`, `AiAssessmentResult`, `CombinedReport`, `UserFeedback`, `AuditEvent`, `DatasetProvenance`), plus runtime configuration parameters.
- **Interactions:** Accessed solely by the Spring Boot backend over parameterized queries and transactional boundaries.

### 3.11 Audit & Administration Component (`FR-ADM-01`–`06`)
- **Responsibilities:** Records append-only `AuditEvent` entries across security and workflow actions; provides Administrator endpoints for user account/role lifecycle management, runtime configuration management, `ProcessingJob` monitoring, system activity summaries, and `DatasetProvenance` curation—while respecting metadata-scoped privacy boundaries (`NFR-PRIV-03`).
- **Interactions:** Receives events from Auth, Upload, Report, and Error handlers; queries aggregated metadata and audit records from PostgreSQL.

---

## 4. Containerization & Deployment Topology (Logical)

```mermaid
flowchart TB
    subgraph DockerHost["Docker Compose Environment (Capstone Deployment)"]
        C1["Container 1: React Frontend"]
        C2["Container 2: Spring Boot Backend"]
        C3["Container 3: PostgreSQL Database"]
        V1[("Persistent Volume: Secure Document Storage")]
        V2[("Persistent Volume: PostgreSQL Data")]
    end
    C1 -->|"/api/v1/* over internal network"| C2
    C2 --> C3
    C2 --- V1
    C3 --- V2
```

---

## 5. Finalized Architectural Decisions & Configurable Parameters

| Architectural Aspect | Finalized MVP Design Decision | Reference |
| :--- | :--- | :--- |
| **Frontend Language** | React standardized on **TypeScript** (`.tsx`) consuming `/api/v1/` REST APIs | `ASM-07` |
| **Auth Transport** | **`HttpOnly` cookie-based authentication** with CSRF protection & CORS allowlisting | `ASM-11` |
| **Faculty Onboarding** | Self-registered Faculty accounts start as `PENDING_APPROVAL` and require Admin approval | `ASM-04` |
| **Faculty Review Scope** | Faculty can review only own uploads plus documents explicitly shared by the owner | `ASM-05` |
| **Execution Mode** | **Spring Boot asynchronous processing** with `ProcessingJob` status polling | `ASM-08` |
| **AI Assessment Baseline** | Transparent, explainable statistical/stylometric Java baseline behind a replaceable interface; no authorship proof or guaranteed accuracy claims | `ASM-09` |
| **Report Export Format** | **PDF** primary downloadable format; internal report data kept structured for future integrations | `ASM-06` |
| **Data Retention** | Configurable **180-day** retention period with owner/admin deletion cascade | `ASM-10` |
| **Original Filename Cap** | Proposed **255-character** limit (`VARCHAR(255)`) | `VAL-01` |
| **Upper Word/Page Guard** | Configurable validation hook; exact threshold deferred to future performance and security testing | `VAL-02` |
