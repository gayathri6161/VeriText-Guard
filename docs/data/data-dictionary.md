# Conceptual Data Dictionary — VeriText Guard

**Document ID:** `DAT-DD-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 3 – Data Collection & Data Dictionary  
**Target Persistence:** PostgreSQL *(Conceptual Model Only — No SQL DDL or Tables Created in Step 3)*

---

## 1. Conceptual Entity-Relationship Overview

```text
Role (1) ────────< (N) User (1) ────────< (N) UploadedDocument (1) ──── (1) DocumentMetadata
                        │                         │                         │
                        │                         ├── (1) TextExtractionRecord
                        │                         │
                        ├────< (N) ProcessingJob (1) ──┬── (1) PlagiarismResult ──< (N) PlagiarismMatch >── (1) DatasetProvenance
                        │                              ├── (1) AiAssessmentResult
                        │                              └── (1) CombinedReport ──< (N) UserFeedback
                        │
                        └────< (N) AuditEvent
```

*Note:* `UploadedDocument` may also maintain an authorized review link (e.g., `assigned_reviewer_id` referencing `User` or explicit sharing scope per `ASM-05` and `FR-RPT-04`).

---

## 2. Logical Entity Definitions

### 2.1 Entity 1: Users and Roles

#### `Role`
| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `role_id` | Unique identifier for a system role | `UUID` | Required | `a1b2c3d4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `role_name` | Canonical RBAC role identifier | `VARCHAR(32)` | Required | `ROLE_STUDENT` | Enum: `ROLE_STUDENT`, `ROLE_FACULTY`, `ROLE_ADMIN`; unique | Referenced by `User.role_id` |
| `description` | Human-readable role summary | `VARCHAR(255)` | Required | `Student self-check and submission role` | Non-blank, max 255 chars | — |

#### `User`
| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `user_id` | Unique identifier for a user account | `UUID` | Required | `11f0a220-...` | Valid UUID v4 | Primary Key (`PK`) |
| `email` | Unique institutional/login email address | `VARCHAR(255)` | Required | `student01@example.edu` | Valid RFC-compliant email format, lowercase normalized, unique | — |
| `full_name` | Display name of the user | `VARCHAR(120)` | Required | `Alex Rivera` | 2–120 chars, trimmed, no control chars | — |
| `password_hash` | Adaptive cryptographic password hash | `VARCHAR(255)` | Required | `$2a$12$...` | Never plaintext; BCrypt hash output (`NFR-SEC-01`) | — |
| `role_id` | Assigned primary system role | `UUID` | Required | `a1b2c3d4-...` | Must match an existing `Role.role_id` | Foreign Key (`FK`) → `Role` |
| `account_status` | Lifecycle and faculty approval state | `VARCHAR(32)` | Required | `ACTIVE` | Enum: `PENDING_APPROVAL`, `ACTIVE`, `DEACTIVATED` | — |
| `created_at` | Account registration timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:00:00Z` | UTC ISO-8601 timestamp | — |
| `updated_at` | Last profile/role update timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:05:00Z` | UTC timestamp ≥ `created_at` | — |

---

### 2.2 Entity 2: Uploaded Documents (`UploadedDocument`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `document_id` | Unique identifier for an uploaded document | `UUID` | Required | `d4e5f6a7-...` | Valid UUID v4 | Primary Key (`PK`) |
| `owner_user_id` | User who uploaded the document | `UUID` | Required | `11f0a220-...` | Must exist in `User`; must hold `ROLE_STUDENT` or `ROLE_FACULTY` | Foreign Key (`FK`) → `User` |
| `authorized_reviewer_id` | Optional faculty reviewer granted access (`ASM-05`) | `UUID` | Optional | `99c8b7a6-...` | If set, must reference an active `User` with `ROLE_FACULTY` | Foreign Key (`FK`) → `User` |
| `storage_key` | Sanitized internal storage path or object key | `VARCHAR(512)` | Required | `uploads/2026/12/d4e5f6a7.pdf` | UUID-derived safe path; no `../` traversal | — |
| `sha256_checksum` | SHA-256 hex digest of raw uploaded bytes | `CHAR(64)` | Required | `e3b0c44298fc...` | 64 lowercase hex characters | Used for integrity & duplicate detection |
| `validation_status` | Current validation/intake lifecycle status | `VARCHAR(32)` | Required | `VALIDATED` | Enum: `UPLOADED`, `VALIDATING`, `VALIDATED`, `VALIDATION_FAILED`, `DELETED` | — |
| `retention_expires_at` | Scheduled automatic purge/expiry date (`NFR-PRIV-02`) | `TIMESTAMPTZ` | Required | `2027-06-14T10:00:00Z` | Computed from configured retention days (default 180) | — |
| `uploaded_at` | Upload completion timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:15:00Z` | UTC ISO-8601 timestamp | — |
| `deleted_at` | Soft-delete or payload purge timestamp | `TIMESTAMPTZ` | Optional | `null` | Set when owner or admin deletes document | — |

---

### 2.3 Entity 3: Document Metadata (`DocumentMetadata`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `metadata_id` | Unique metadata record ID | `UUID` | Required | `m1a2b3c4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `document_id` | Parent uploaded document | `UUID` | Required | `d4e5f6a7-...` | Unique 1:1 link to `UploadedDocument` | Foreign Key (`FK`) → `UploadedDocument` |
| `document_title` | User-provided title or derived display title | `VARCHAR(200)` | Required | `Capstone Ethics Essay Draft` | 1–200 chars, sanitized HTML/control chars | — |
| `course_or_context_tag` | Optional course code or assignment tag | `VARCHAR(80)` | Optional | `CS-490-CAPSTONE` | Max 80 chars; alphanumeric, spaces, `-`, `_` | — |
| `original_filename` | Sanitized display name of original uploaded file | `VARCHAR(255)` | Required | `ethics_essay.docx` | Stripped of path prefixes; max 255 chars | — |
| `declared_extension` | Lowercase file extension | `VARCHAR(16)` | Required | `docx` | Allowed set: `txt`, `pdf`, `docx` | — |
| `detected_mime_type` | Server-detected MIME type via signature inspection | `VARCHAR(128)` | Required | `application/vnd.openxmlformats-officedocument.wordprocessingml.document` | Must match allowed MIME mapping for `declared_extension` | — |
| `file_size_bytes` | Raw byte size of uploaded file | `BIGINT` | Required | `245120` | `1 <= file_size_bytes <= max_upload_bytes` (default 10 MB) | — |
| `language_hint` | Detected or declared primary text language | `VARCHAR(16)` | Optional | `en` | ISO 639-1 code (MVP focus: `en`) | — |

---

### 2.4 Entity 4: Text Extraction Records (`TextExtractionRecord`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `extraction_id` | Unique text extraction record ID | `UUID` | Required | `e1f2a3b4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `document_id` | Parent document processed | `UUID` | Required | `d4e5f6a7-...` | Unique 1:1 link to `UploadedDocument` | Foreign Key (`FK`) → `UploadedDocument` |
| `extracted_text` | Normalized UTF-8 plain text body | `TEXT` | Optional | `Dense urban centers routinely...` | Required if `extraction_status = SUCCESS`; purged upon deletion | — |
| `word_count` | Count of tokenized words extracted | `INTEGER` | Required | `152` | `>= 0`; must be `>= min_word_count` (default 50) for analysis | — |
| `character_count` | Total normalized UTF-8 character count | `INTEGER` | Required | `984` | `>= 0` | — |
| `extraction_status` | Outcome of plain-text extraction | `VARCHAR(32)` | Required | `SUCCESS` | Enum: `SUCCESS`, `FAILED_NO_TEXT`, `FAILED_CORRUPTED`, `FAILED_TOO_SHORT` | — |
| `extraction_method` | Parser module identifier used | `VARCHAR(64)` | Required | `UTF8_PLAIN_TEXT_READER` | Non-blank identifier | — |
| `error_detail` | Safe diagnostic message if extraction failed | `VARCHAR(500)` | Optional | `No extractable text layer found in PDF` | Populated only on failure; sanitized | — |
| `extracted_at` | Extraction completion timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:15:02Z` | UTC ISO-8601 timestamp | — |

---

### 2.5 Entity 5: Processing Jobs (`ProcessingJob`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `job_id` | Unique processing job identifier | `UUID` | Required | `j1k2l3m4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `document_id` | Document being analyzed | `UUID` | Required | `d4e5f6a7-...` | Must reference valid `UploadedDocument` | Foreign Key (`FK`) → `UploadedDocument` |
| `initiated_by_user_id` | User who triggered analysis (`WF-02`/`WF-04`) | `UUID` | Required | `11f0a220-...` | Must match document owner or authorized user | Foreign Key (`FK`) → `User` |
| `job_status` | Current workflow execution state | `VARCHAR(32)` | Required | `COMPLETED` | Enum: `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED` | — |
| `failure_code` | Standardized diagnostic error code on failure | `VARCHAR(64)` | Optional | `ERR_TEXT_TOO_SHORT` | Null unless `job_status = FAILED` | — |
| `failure_message` | User-safe explanation of failure | `VARCHAR(500)` | Optional | `Document contains fewer than 50 words.` | Null unless `job_status = FAILED` | — |
| `created_at` | Job enqueue timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:15:03Z` | UTC ISO-8601 timestamp | — |
| `started_at` | Execution start timestamp | `TIMESTAMPTZ` | Optional | `2026-12-16T10:15:04Z` | UTC timestamp `>= created_at` | — |
| `completed_at` | Execution completion/failure timestamp | `TIMESTAMPTZ` | Optional | `2026-12-16T10:15:07Z` | UTC timestamp `>= started_at` | — |
| `duration_ms` | Wall-clock processing time in milliseconds (`SC-04`) | `BIGINT` | Optional | `3120` | Non-negative integer | — |

---

### 2.6 Entity 6: Plagiarism Analysis Results (`PlagiarismResult` & `PlagiarismMatch`)

#### `PlagiarismResult`
| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `plagiarism_result_id` | Unique plagiarism result ID | `UUID` | Required | `p1r2e3s4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `job_id` | Parent completed processing job | `UUID` | Required | `j1k2l3m4-...` | Unique 1:1 link to `ProcessingJob` | Foreign Key (`FK`) → `ProcessingJob` |
| `overall_similarity_pct` | Computed corpus similarity percentage | `NUMERIC(5,2)` | Required | `42.50` | `0.00 <= value <= 100.00` | — |
| `similarity_band` | Categorical label for similarity level | `VARCHAR(32)` | Required | `MODERATE_SIMILARITY` | Enum: `NONE_DETECTED`, `LOW_SIMILARITY`, `MODERATE_SIMILARITY`, `HIGH_SIMILARITY` | — |
| `corpus_doc_count` | Number of enabled reference corpus docs compared | `INTEGER` | Required | `24` | `>= 0` | — |
| `corpus_scope_notice` | Explicit statement defining corpus bounds | `TEXT` | Required | `Compared solely against VeriText Guard's managed reference corpus.` | Non-blank mandatory disclosure | — |
| `algorithm_version` | Plagiarism engine version identifier | `VARCHAR(32)` | Required | `ngram-tfidf-v1.0` | Non-blank string | — |
| `created_at` | Result generation timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:15:06Z` | UTC ISO-8601 timestamp | — |

#### `PlagiarismMatch` *(Child Passage Match Records)*
| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `match_id` | Unique matched passage ID | `UUID` | Required | `m9a8t7c6-...` | Valid UUID v4 | Primary Key (`PK`) |
| `plagiarism_result_id` | Parent plagiarism result | `UUID` | Required | `p1r2e3s4-...` | Must exist in `PlagiarismResult` | Foreign Key (`FK`) → `PlagiarismResult` |
| `corpus_entry_id` | Matched reference corpus item | `UUID` | Required | `c0r1p2u3-...` | Must exist in `DatasetProvenance` | Foreign Key (`FK`) → `DatasetProvenance` |
| `match_similarity_pct` | Contribution percentage of this source match | `NUMERIC(5,2)` | Required | `38.20` | `0.00 <= value <= 100.00` | — |
| `submitted_start_offset` | Start character offset in submitted plain text | `INTEGER` | Required | `180` | `>= 0` | — |
| `submitted_end_offset` | End character offset in submitted plain text | `INTEGER` | Required | `520` | `> submitted_start_offset` | — |
| `matched_excerpt` | Highlighted matching text excerpt | `TEXT` | Required | `Building supply chain resilience...` | Non-empty snippet | — |

---

### 2.7 Entity 7: AI-Content Assessment Results (`AiAssessmentResult`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `ai_result_id` | Unique AI-content assessment result ID | `UUID` | Required | `a1i2r3e4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `job_id` | Parent completed processing job | `UUID` | Required | `j1k2l3m4-...` | Unique 1:1 link to `ProcessingJob` | Foreign Key (`FK`) → `ProcessingJob` |
| `ai_likelihood_score` | Probabilistic AI-likelihood indicator (`0–100%`) | `NUMERIC(5,2)` | Required | `68.40` | `0.00 <= value <= 100.00` | — |
| `likelihood_band` | Interpretable probabilistic band | `VARCHAR(32)` | Required | `MODERATE_LIKELIHOOD` | Enum: `LOW_LIKELIHOOD`, `MODERATE_LIKELIHOOD`, `ELEVATED_LIKELIHOOD` | — |
| `signal_breakdown` | Structured linguistic/statistical feature indicators | `JSONB` | Required | `{"sentenceLengthVariance": 4.2, "lexicalDiversity": 0.58}` | Valid JSON object with documented metric keys | — |
| `probabilistic_disclaimer` | Mandatory disclaimer stating AI detection is probabilistic | `TEXT` | Required | `AI-content assessment is probabilistic, not 100% accurate, and requires human review.` | Non-blank mandatory disclosure (`NFR-PRIV-04`) | — |
| `model_version` | Java scoring model/heuristic version | `VARCHAR(32)` | Required | `stylometric-v1.0` | Non-blank string | — |
| `created_at` | Assessment completion timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:15:07Z` | UTC ISO-8601 timestamp | — |

---

### 2.8 Entity 8: Combined Reports (`CombinedReport`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `report_id` | Unique combined report identifier | `UUID` | Required | `r1e2p3o4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `job_id` | Associated completed analysis job | `UUID` | Required | `j1k2l3m4-...` | Unique 1:1 link to `ProcessingJob` | Foreign Key (`FK`) → `ProcessingJob` |
| `plagiarism_result_id` | Linked plagiarism result | `UUID` | Required | `p1r2e3s4-...` | Must belong to the same `job_id` | Foreign Key (`FK`) → `PlagiarismResult` |
| `ai_result_id` | Linked AI-content assessment result | `UUID` | Required | `a1i2r3e4-...` | Must belong to the same `job_id` | Foreign Key (`FK`) → `AiAssessmentResult` |
| `report_format` | Exported deliverable format (`ASM-06`) | `VARCHAR(16)` | Required | `PDF` | Enum: `PDF`, `HTML`, `JSON` (proposed default `PDF`) | — |
| `human_review_notice` | Mandatory human-in-the-loop disclaimer | `TEXT` | Required | `Consequential academic decisions require human review.` | Non-blank mandatory field (`FR-ANL-06`) | — |
| `report_storage_key` | Optional cached report file reference | `VARCHAR(512)` | Optional | `reports/2026/12/r1e2p3o4.pdf` | Safe path if pre-generated | — |
| `generated_at` | Report generation timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T10:15:08Z` | UTC ISO-8601 timestamp | — |

---

### 2.9 Entity 9: User Feedback (`UserFeedback`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `feedback_id` | Unique user feedback record ID | `UUID` | Required | `f1e2e3d4-...` | Valid UUID v4 | Primary Key (`PK`) |
| `report_id` | Combined report being reviewed/annotated | `UUID` | Required | `r1e2p3o4-...` | Must exist in `CombinedReport` | Foreign Key (`FK`) → `CombinedReport` |
| `submitted_by_user_id` | Authorized Student or Faculty reviewer submitting feedback | `UUID` | Required | `99c8b7a6-...` | Must be authorized to view `report_id` | Foreign Key (`FK`) → `User` |
| `feedback_category` | Classification of user/reviewer observation | `VARCHAR(32)` | Required | `FALSE_POSITIVE_CONCERN` | Enum: `HELPFUL`, `FALSE_POSITIVE_CONCERN`, `CORPUS_GAP`, `HUMAN_REVIEW_NOTE` | — |
| `comment_text` | Reviewer notes or human-review rationale | `TEXT` | Optional | `Technical terminology lowered burstiness; human review confirms original draft.` | Max 2,000 chars, sanitized | — |
| `created_at` | Feedback submission timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T11:00:00Z` | UTC ISO-8601 timestamp | — |

---

### 2.10 Entity 10: Audit Events (`AuditEvent`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `audit_event_id` | Unique immutable audit record ID | `UUID` | Required | `a9u8d7i6-...` | Valid UUID v4 | Primary Key (`PK`) |
| `occurred_at` | Exact UTC timestamp of audited event | `TIMESTAMPTZ` | Required | `2026-12-16T10:15:08Z` | UTC ISO-8601 timestamp | — |
| `actor_user_id` | User initiating the action (null for anonymous failed login) | `UUID` | Optional | `11f0a220-...` | References `User.user_id` when authenticated | Foreign Key (`FK`) → `User` |
| `actor_role` | Role held at event time | `VARCHAR(32)` | Required | `ROLE_STUDENT` | Enum: `ROLE_STUDENT`, `ROLE_FACULTY`, `ROLE_ADMIN`, `ANONYMOUS` | — |
| `action_type` | Standardized audit action code | `VARCHAR(64)` | Required | `REPORT_DOWNLOADED` | Controlled enum (e.g., `LOGIN_SUCCESS`, `LOGIN_FAILED`, `DOC_UPLOADED`, `ANALYSIS_STARTED`, `REPORT_DOWNLOADED`, `DOC_DELETED`, `ROLE_CHANGED`, `CONFIG_UPDATED`, `ACCESS_DENIED`) | — |
| `target_entity_type` | Logical entity affected | `VARCHAR(64)` | Optional | `CombinedReport` | Max 64 chars | — |
| `target_entity_id` | Identifier of affected entity | `UUID` | Optional | `r1e2p3o4-...` | Valid UUID when targeting an entity | — |
| `outcome` | Result of attempted action | `VARCHAR(16)` | Required | `SUCCESS` | Enum: `SUCCESS`, `DENIED`, `FAILURE` | — |
| `client_context` | Sanitized request origin / IP hash or session reference | `VARCHAR(128)` | Optional | `192.0.2.10 (session-a4f2)` | Never stores raw passwords or tokens | — |
| `details_summary` | Non-sensitive operational summary | `VARCHAR(500)` | Optional | `Downloaded combined report PDF` | Max 500 chars; zero raw document text or secrets | — |

---

### 2.11 Entity 11: Dataset Provenance (`DatasetProvenance`)

| Field Name | Description | Proposed Data Type | Required / Optional | Example Value | Validation Rule | Related Entity / Relationship |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `corpus_entry_id` | Unique reference corpus / dataset entry ID | `UUID` | Required | `c0r1p2u3-...` | Valid UUID v4 | Primary Key (`PK`) |
| `external_doc_code` | Human-readable provenance code (e.g., manifest ID) | `VARCHAR(64)` | Required | `VTG-ORG-001` | Unique, alphanumeric + `-` | — |
| `title` | Title of reference/benchmark document | `VARCHAR(255)` | Required | `Supply Chain Resilience Strategies` | 1–255 chars | — |
| `dataset_category` | Corpus or benchmark group | `VARCHAR(64)` | Required | `plagiarism-originals` | Non-blank string | — |
| `source_type` | Provenance classification | `VARCHAR(64)` | Required | `SYNTHETIC` | Enum: `PUBLIC_DOMAIN`, `OPEN_LICENSE`, `SYNTHETIC`, `EXPLICITLY_CONSENTED` | — |
| `license_status` | Verified license or consent basis | `VARCHAR(128)` | Required | `Synthetic Capstone Test Asset` | Non-blank; commercial/research terms verified | — |
| `source_url_or_ref` | Origin URL, citation, or internal path | `VARCHAR(512)` | Required | `data/sample/plagiarism-originals/vtg-org-001-supply-chain-resilience.txt` | Non-blank URI or repository path | — |
| `indexed_text` | Plain text indexed for corpus similarity checks | `TEXT` | Required | `Global manufacturing networks spent decades...` | Non-empty UTF-8 text | — |
| `is_enabled` | Whether entry is active in `WF-05` comparisons | `BOOLEAN` | Required | `true` | Boolean; controlled by `ROLE_ADMIN` (`FR-ADM-06`) | — |
| `added_by_user_id` | Administrator who registered the entry | `UUID` | Optional | `00a1d2m3-...` | References `User` (`ROLE_ADMIN`) | Foreign Key (`FK`) → `User` |
| `ingested_at` | Ingestion timestamp | `TIMESTAMPTZ` | Required | `2026-12-16T09:00:00Z` | UTC ISO-8601 timestamp | — |
