# Use-Case Design & Actor Permissions — VeriText Guard

**Document ID:** `DES-UC-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Aligned Sources:** `REQ-STK-001`, `REQ-FR-001`, `DAT-PRV-001`

---

## 1. Use-Case Diagram

```mermaid
flowchart LR
    STU(["Student"])
    FAC(["Faculty / Reviewer"])
    ADM(["Administrator"])

    subgraph System["VeriText Guard System Boundary"]
        UC1["UC-01: Register & Log In"]
        UC2["UC-02: Upload Document"]
        UC3["UC-03: View Processing Status"]
        UC4["UC-04: View & Download Combined Report"]
        UC5["UC-05: View Own Analysis History"]
        UC6["UC-06: View Authorized Review History"]
        UC7["UC-07: Review Limitations & Disclaimers"]
        UC8["UC-08: Provide Report Feedback"]
        UC9["UC-09: Manage User Accounts & Roles"]
        UC10["UC-10: Monitor Processing Operations"]
        UC11["UC-11: View Audit Logs"]
        UC12["UC-12: Manage System Configuration & Corpus"]
    end

    STU --- UC1
    STU --- UC2
    STU --- UC3
    STU --- UC4
    STU --- UC5
    STU --- UC7
    STU --- UC8

    FAC --- UC1
    FAC --- UC2
    FAC --- UC3
    FAC --- UC4
    FAC --- UC6
    FAC --- UC7
    FAC --- UC8

    ADM --- UC1
    ADM --- UC9
    ADM --- UC10
    ADM --- UC11
    ADM --- UC12
```

---

## 2. Actor Roles, Use Cases & Permission Boundaries

### 2.1 Student (`ROLE_STUDENT`)
- **Primary Goal:** Self-check academic drafts prior to submission and understand similarity overlaps and probabilistic AI indicators without exposing private drafts to unauthorized users.
- **Permitted Use Cases:**
  - `UC-01` Register & Log In (account created directly as `ACTIVE` student).
  - `UC-02` Upload Document (`.txt`, text-based `.pdf`, `.docx`; initiates validation, extraction, and analysis).
  - `UC-03` View Processing Status (status of own `ProcessingJob` records).
  - `UC-04` View & Download Combined Report (own reports only, including plagiarism + AI assessment).
  - `UC-05` View Permitted Analysis History (strictly filtered to `owner_user_id = currentUser.id`).
  - `UC-07` Review Results & Limitations (reads corpus-scope notice, probabilistic AI notice, and human-review warning).
  - `UC-08` Provide Feedback (`UserFeedback` on own Combined Reports).
  - *(Optional lifecycle action per `FR-DOC-05`: delete own uploaded document.)*
- **Data Isolation Constraints:** Cannot access, query, or infer documents, jobs, reports, or histories belonging to any other Student or Faculty user. Cannot access Admin endpoints.

---

### 2.2 Faculty / Reviewer (`ROLE_FACULTY`)
- **Primary Goal:** Upload academic documents for checking and review authorized analysis results and Combined Reports as human-in-the-loop decision support.
- **Permitted Use Cases:**
  - `UC-01` Register & Log In (faculty privileges gated by verification/approval policy `FR-AUTH-02`, `ASM-04`).
  - `UC-02` Upload Document (same validated upload and analysis workflow as Students).
  - `UC-03` View Processing Status (jobs for own uploads and authorized review documents).
  - `UC-04` View & Download Combined Report (own uploads and explicitly authorized student submissions).
  - `UC-06` View Permitted Analysis History (strictly scoped to `owner_user_id = currentUser.id` OR `authorized_reviewer_id = currentUser.id` per `FR-RPT-04`, `ASM-05`).
  - `UC-07` Review Results & Limitations (applies human academic judgment; prohibited from treating AI scores as standalone proof).
  - `UC-08` Provide Feedback (`UserFeedback` / human-review notes on authorized reports).
- **Data Isolation Constraints:** Private student self-check drafts that have **not** been shared/assigned to the Faculty member remain completely hidden (`NFR-PRIV-03`). Cannot manage global configurations or view system audit logs.

---

### 2.3 Administrator (`ROLE_ADMIN`)
- **Primary Goal:** Govern user accounts and faculty role verification, monitor platform processing health, review security audit logs, and manage application settings and reference corpus datasets.
- **Permitted Use Cases:**
  - `UC-01` Log In (provisioned/managed admin account).
  - `UC-09` Manage User Accounts (`PENDING_APPROVAL` faculty activation, `ACTIVE`/`DEACTIVATED` toggling, role governance; safeguards against locking out sole admin).
  - `UC-10` Monitor Processing Operations (view `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED` job metrics, durations, and failure codes).
  - `UC-11` View Audit Logs (chronological, read-only search/filter across `AuditEvent` records).
  - `UC-12` Manage System-Level Settings & Reference Corpus (configure upload size limit, min word count, retention days, display bands; manage `DatasetProvenance` entries).
- **Metadata-Scoped Privacy Constraint:** Administrator operational monitoring and audit views expose **metadata, IDs, statuses, and sanitized diagnostic codes**—not raw student essay text or private Combined Report contents (`DAT-PRV-001` Section 2.3).

---

## 3. Actor-to-Permission Matrix

| Operation / Resource | Student (`ROLE_STUDENT`) | Faculty / Reviewer (`ROLE_FACULTY`) | Administrator (`ROLE_ADMIN`) |
| :--- | :---: | :---: | :---: |
| Register Account | Yes | Yes (approval gated) | Managed / Seeded |
| Upload Document & Trigger Analysis | Yes (own) | Yes (own) | Corpus ingestion only (`DatasetProvenance`) |
| View Processing Job Status | Own jobs | Own + authorized jobs | All jobs (metadata & error codes) |
| View & Download Combined Report | Own reports | Own + authorized reports | Denied by default (metadata-scoped) |
| View Analysis History | Own history only | Own + authorized history | Aggregated activity metrics |
| Submit Report Feedback | Own reports | Own + authorized reports | Read summary / operational review |
| Delete Document | Own documents | Own uploaded documents | Retention / policy purge |
| Manage Users & Approve Faculty | No | No | Yes |
| View Audit Logs | No | No | Yes (read-only) |
| Manage App Config & Corpus | No | No | Yes |
