# Privacy, Security & Data Retention Policy — VeriText Guard

**Document ID:** `DAT-PRV-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 3 – Data Collection & Data Dictionary  
**Aligned Requirements:** `NFR-SEC-01`–`06`, `NFR-PRIV-01`–`04`, `FR-DOC-05`, `FR-ADM-03`

---

## 1. Core Privacy & Security Principles

VeriText Guard processes academic drafts and verification reports that may contain sensitive coursework or institutional review data. All storage, access, and lifecycle rules enforce least-privilege access so that **documents and analysis results are never exposed to unauthorized users**.

### 1.1 Data Minimization (`NFR-PRIV-01`)
- Only minimal user account attributes (`user_id`, `email`, `full_name`, `password_hash`, `role_id`, `account_status`) are collected for authentication and provenance.
- The system does not collect unnecessary demographic attributes, student government IDs, or payment details.
- **Sample Dataset Rule:** Zero real personal information (PII) or unconsented real student submissions are stored in `data/sample/` or `dataset-manifest.csv`.

### 1.2 User Consent & Corpus Provenance
- Uploaded student drafts are **never** silently absorbed into the global plagiarism reference corpus (`DatasetProvenance`).
- Reference corpus entries must strictly belong to one of four verified provenance categories: `PUBLIC_DOMAIN`, `OPEN_LICENSE`, `SYNTHETIC`, or `EXPLICITLY_CONSENTED`.
- Users acknowledge at registration/upload that uploaded text is processed solely to perform plagiarism analysis (`WF-05`), probabilistic AI-content assessment (`WF-06`), combined report generation (`WF-08`), and authorized review/history retrieval (`WF-09`).

---

## 2. Ownership, RBAC & Data Isolation

### 2.1 Document Ownership
- Every `UploadedDocument` is bound to a mandatory `owner_user_id` (`ROLE_STUDENT` or `ROLE_FACULTY`).
- Ownership grants permission to initiate analysis, view results, download Combined Reports, and delete the document (`FR-DOC-05`).

### 2.2 Student / Faculty Data Separation (`NFR-PRIV-03`, `FR-RPT-04`)
- **Students (`ROLE_STUDENT`):** Strictly isolated to documents where `owner_user_id = currentUser.id`. Students cannot enumerate, read, or download another student's or faculty member's uploads or reports.
- **Faculty / Reviewers (`ROLE_FACULTY`):** Can access:
  1. Documents they directly uploaded (`owner_user_id = currentUser.id`), and
  2. Student documents explicitly shared/assigned to their authorized review scope (`authorized_reviewer_id = currentUser.id`, pending final confirmation of `ASM-05`).
- Private student self-check drafts that have not been shared remain invisible to faculty members.

### 2.3 Administrator Access Boundaries (`FR-ADM-01`–`06`)
- **Administrators (`ROLE_ADMIN`)** manage user accounts, inspect audit logs, update system configurations, monitor `ProcessingJob` statuses, and curate `DatasetProvenance`.
- Operational dashboards and `AuditEvent` records expose identifiers, timestamps, statuses, and error codes—**not** raw student essay bodies or private report payloads unless explicitly required by authorized policy/troubleshooting (which itself is audit-logged).

---

## 3. Secure File Storage & Sensitive Information Handling

| Control Area | Requirement |
| :--- | :--- |
| **Non-Executable Storage** | Uploaded files are stored outside web-public static directories using UUID-derived `storage_key` names (`uploads/YYYY/MM/<uuid>.<ext>`), preventing path traversal and direct URL execution (`NFR-SEC-03`). |
| **Integrity Checksums** | Every file's `sha256_checksum` is recorded on upload to verify storage integrity and detect duplicates. |
| **Password & Secret Hygiene** | Passwords are stored exclusively as adaptive BCrypt hashes (`NFR-SEC-01`). Database credentials and secrets reside in environment/Docker configuration, never in source control (`NFR-SEC-05`). |
| **PII Stripping in Logs** | Application logs and `AuditEvent.details_summary` must never log raw passwords, auth tokens, or full extracted document text. |
| **Parser Hardening** | Document parsers (`.pdf`, `.docx`) must run safely without executing embedded macros, external XML entities (XXE), or unbounded decompression ("zip bombs"). |

---

## 4. Retention, Deletion & Backup Policy

### 4.1 Retention Lifecycle (`NFR-PRIV-02`, `ASM-10`)
- **Configurable Retention Window:** Default `180 days` from `uploaded_at` (`retention_expires_at`), adjustable by `ROLE_ADMIN` via application configuration (`FR-ADM-04`).
- **Owner / Admin Deletion (`FR-DOC-05`):** Users may delete their own uploaded documents at any time; Administrators may purge expired or policy-flagged items.
- **Cascade Purge Behavior:** When a document is deleted or expires:
  1. Raw binary file at `storage_key` is permanently deleted from storage.
  2. `TextExtractionRecord.extracted_text`, `PlagiarismMatch.matched_excerpt`, and cached `CombinedReport` file artifacts are purged/nulled.
  3. Non-sensitive `AuditEvent` history (actor ID, timestamp, `DOC_DELETED` action) is retained for security traceability without retaining document prose.

### 4.2 Audit Logging (`FR-ADM-03`, `NFR-SEC-06`)
- `AuditEvent` records are **append-only** via application APIs/UI (`ROLE_ADMIN` read-only viewing; no edit/delete endpoints).
- Audited events include: authentication attempts (`LOGIN_SUCCESS`, `LOGIN_FAILED`), `ROLE_CHANGED`, `DOC_UPLOADED`, `ANALYSIS_STARTED`, `REPORT_DOWNLOADED`, `DOC_DELETED`, `CONFIG_UPDATED`, and `ACCESS_DENIED` (RBAC/IDOR blocks).

### 4.3 Backup Considerations
- PostgreSQL backups (and stored upload volume snapshots, if enabled) should be encrypted at rest, access-restricted to infrastructure administrators, and governed by a bounded backup rotation schedule (e.g., 30 days) so deleted user documents are not preserved indefinitely in stale backups.
- Before any backup or test snapshot is shared for debugging, document text tables must be anonymized or replaced with synthetic fixtures (`data/sample/`).
