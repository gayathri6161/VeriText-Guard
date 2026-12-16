# Logical Database Design — VeriText Guard

**Document ID:** `DES-DB-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Target RDBMS:** PostgreSQL *(Logical Design Only — No SQL Tables or Migrations Created in Step 4)*

---

## 1. Design Principles

1. **Relational Integrity & UUID Primary Keys:** All 13 entities use `UUID` primary keys to prevent sequential ID enumeration across REST URLs (reinforcing IDOR prevention alongside server-side ownership checks).
2. **Strict Separation of Auth, Documents, Analysis, and Audit:** Metadata (`DocumentMetadata`), extracted text (`TextExtractionRecord`), job telemetry (`ProcessingJob`), and audit logs (`AuditEvent`) reside in dedicated logical tables so list queries, admin monitoring, and retention purges do not scan large `TEXT` columns unnecessarily.
3. **Immutable Audit Trail Semantics:** `AuditEvent` supports append-only inserts from application services and paginated read-only queries for `ROLE_ADMIN`.

---

## 2. Logical Table & Constraint Mapping

| Logical Entity | Proposed PostgreSQL Table | Primary Key | Unique Constraints | Key Foreign Keys |
| :--- | :--- | :--- | :--- | :--- |
| `Role` | `roles` | `role_id` | `role_name` | — |
| `User` | `users` | `user_id` | `email` | `role_id → roles` |
| `UploadedDocument` | `uploaded_documents` | `document_id` | Composite `(owner_user_id, sha256_checksum)` where `deleted_at IS NULL` *(enforces `409` duplicate check)* | `owner_user_id → users`, `authorized_reviewer_id → users` |
| `DocumentMetadata` | `document_metadata` | `metadata_id` | `document_id` (`1:1`) | `document_id → uploaded_documents` |
| `TextExtractionRecord` | `text_extraction_records` | `extraction_id` | `document_id` (`1:1`) | `document_id → uploaded_documents` |
| `ProcessingJob` | `processing_jobs` | `job_id` | — | `document_id → uploaded_documents`, `initiated_by_user_id → users` |
| `PlagiarismResult` | `plagiarism_results` | `plagiarism_result_id` | `job_id` (`1:1`) | `job_id → processing_jobs` |
| `PlagiarismMatch` | `plagiarism_matches` | `match_id` | — | `plagiarism_result_id → plagiarism_results`, `corpus_entry_id → dataset_provenance` |
| `AiAssessmentResult` | `ai_assessment_results` | `ai_result_id` | `job_id` (`1:1`) | `job_id → processing_jobs` |
| `CombinedReport` | `combined_reports` | `report_id` | `job_id` (`1:1`) | `job_id → processing_jobs`, `plagiarism_result_id`, `ai_result_id` |
| `UserFeedback` | `user_feedback` | `feedback_id` | — | `report_id → combined_reports`, `submitted_by_user_id → users` |
| `AuditEvent` | `audit_events` | `audit_event_id` | — | `actor_user_id → users` (nullable) |
| `DatasetProvenance` | `dataset_provenance` | `corpus_entry_id` | `external_doc_code` | `added_by_user_id → users` |

*(Plus an `app_configurations` key-value configuration table supporting `FR-ADM-04` settings such as `max_upload_bytes`, `min_word_count`, `retention_days`, and configurable upper word/page guard.)*

---

## 3. Indexing Strategy (`NFR-PERF-04`)

| Table | Indexed Column(s) | Index Type | Query Pattern Supported |
| :--- | :--- | :--- | :--- |
| `users` | `email`, `account_status` | B-tree | Login lookup & Admin pending-faculty approval queue |
| `uploaded_documents` | `(owner_user_id, uploaded_at DESC)` | B-tree | Student Analysis History (`FR-RPT-03`) |
| `uploaded_documents` | `(authorized_reviewer_id, uploaded_at DESC)` | B-tree | Faculty Authorized History (`FR-RPT-04`) |
| `uploaded_documents` | `(owner_user_id, sha256_checksum)` | Partial Unique B-tree | Fast `HTTP 409` duplicate check on upload |
| `uploaded_documents` | `retention_expires_at` | B-tree | Scheduled retention purge lookup (`NFR-PRIV-02`) |
| `processing_jobs` | `(job_status, created_at DESC)` | B-tree | Admin Processing Operations monitor (`FR-ADM-05`) |
| `plagiarism_matches` | `plagiarism_result_id` | B-tree | Fast retrieval of matched passages for Combined Report |
| `audit_events` | `(occurred_at DESC)`, `(actor_user_id, occurred_at DESC)`, `action_type` | B-tree | Admin Audit Log filtering & pagination (`FR-ADM-03`) |
| `dataset_provenance` | `is_enabled` | B-tree | Loading active reference corpus for `WF-05` |

---

## 4. Transactional Boundaries (`NFR-REL-02`)

1. **Upload Intake Transaction:** Persists `UploadedDocument`, `DocumentMetadata`, and initial `AuditEvent` (`DOC_UPLOADED`) atomically after binary storage succeeds; if DB persistence fails, the stored file is cleaned up to prevent orphaned binaries.
2. **Analysis Completion Transaction:** Persists `PlagiarismResult`, `PlagiarismMatch` batch, `AiAssessmentResult`, `CombinedReport`, and transitions `ProcessingJob` to `COMPLETED` inside a single atomic transaction. If an exception occurs, partial result rows roll back and a separate transaction marks `ProcessingJob` as `FAILED` with `failure_code` and `failure_message`.
3. **Deletion / Retention Purge Transaction:** Updates `UploadedDocument.deleted_at`, nulls/purges `TextExtractionRecord.extracted_text` and `PlagiarismMatch.matched_excerpt`, records `DOC_DELETED` in `AuditEvent`, and removes files from Secure Document Storage.

---

## 5. Data Retention, Deletion & Backup Strategy (`DAT-PRV-001`)

- **Default Retention:** `180 days` from `uploaded_at` (`retention_expires_at`), configurable by `ROLE_ADMIN`.
- **Audit Preservation:** Deleting an `UploadedDocument` never deletes historical `AuditEvent` rows; `AuditEvent.details_summary` contains no document prose or PII so security traceability remains intact after content purge.
- **Backups:** PostgreSQL volume snapshots/dumps inside Docker deployments must be encrypted at rest, restricted to infrastructure administrators, and rotated on a bounded schedule (e.g., 30 days) so purged documents do not persist indefinitely.
