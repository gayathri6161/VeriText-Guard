# Entity Relationship (ER) Design — VeriText Guard

**Document ID:** `DES-ER-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Source of Truth:** [data-dictionary.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/data/data-dictionary.md) *(Conceptual & Logical ER Only — No SQL DDL Created)*

---

## 1. Logical Entity Relationship Diagram

```mermaid
erDiagram
    Role ||--o{ User : "assigns role to"
    User ||--o{ UploadedDocument : "owns (owner_user_id)"
    User ||--o{ UploadedDocument : "reviews (authorized_reviewer_id)"
    UploadedDocument ||--|| DocumentMetadata : "described by"
    UploadedDocument ||--|| TextExtractionRecord : "extracted into"
    UploadedDocument ||--o{ ProcessingJob : "analyzed by"
    User ||--o{ ProcessingJob : "initiates"
    ProcessingJob ||--o| PlagiarismResult : "produces"
    ProcessingJob ||--o| AiAssessmentResult : "produces"
    ProcessingJob ||--o| CombinedReport : "compiles"
    PlagiarismResult ||--o{ PlagiarismMatch : "contains"
    DatasetProvenance ||--o{ PlagiarismMatch : "matched source"
    User ||--o{ DatasetProvenance : "ingests (admin)"
    PlagiarismResult ||--|| CombinedReport : "included in"
    AiAssessmentResult ||--|| CombinedReport : "included in"
    CombinedReport ||--o{ UserFeedback : "receives"
    User ||--o{ UserFeedback : "submits"
    User ||--o{ AuditEvent : "triggers (actor)"

    Role {
        UUID role_id PK
        VARCHAR role_name UK
        VARCHAR description
    }

    User {
        UUID user_id PK
        VARCHAR email UK
        VARCHAR full_name
        VARCHAR password_hash
        UUID role_id FK
        VARCHAR account_status
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    UploadedDocument {
        UUID document_id PK
        UUID owner_user_id FK
        UUID authorized_reviewer_id FK
        VARCHAR storage_key
        CHAR sha256_checksum
        VARCHAR validation_status
        TIMESTAMPTZ retention_expires_at
        TIMESTAMPTZ uploaded_at
        TIMESTAMPTZ deleted_at
    }

    DocumentMetadata {
        UUID metadata_id PK
        UUID document_id FK
        VARCHAR document_title
        VARCHAR course_or_context_tag
        VARCHAR original_filename
        VARCHAR declared_extension
        VARCHAR detected_mime_type
        BIGINT file_size_bytes
        VARCHAR language_hint
    }

    TextExtractionRecord {
        UUID extraction_id PK
        UUID document_id FK
        TEXT extracted_text
        INTEGER word_count
        INTEGER character_count
        VARCHAR extraction_status
        VARCHAR extraction_method
        VARCHAR error_detail
        TIMESTAMPTZ extracted_at
    }

    ProcessingJob {
        UUID job_id PK
        UUID document_id FK
        UUID initiated_by_user_id FK
        VARCHAR job_status
        VARCHAR failure_code
        VARCHAR failure_message
        TIMESTAMPTZ created_at
        TIMESTAMPTZ started_at
        TIMESTAMPTZ completed_at
        BIGINT duration_ms
    }

    PlagiarismResult {
        UUID plagiarism_result_id PK
        UUID job_id FK
        NUMERIC overall_similarity_pct
        VARCHAR similarity_band
        INTEGER corpus_doc_count
        TEXT corpus_scope_notice
        VARCHAR algorithm_version
        TIMESTAMPTZ created_at
    }

    PlagiarismMatch {
        UUID match_id PK
        UUID plagiarism_result_id FK
        UUID corpus_entry_id FK
        NUMERIC match_similarity_pct
        INTEGER submitted_start_offset
        INTEGER submitted_end_offset
        TEXT matched_excerpt
    }

    AiAssessmentResult {
        UUID ai_result_id PK
        UUID job_id FK
        NUMERIC ai_likelihood_score
        VARCHAR likelihood_band
        JSONB signal_breakdown
        TEXT probabilistic_disclaimer
        VARCHAR model_version
        TIMESTAMPTZ created_at
    }

    CombinedReport {
        UUID report_id PK
        UUID job_id FK
        UUID plagiarism_result_id FK
        UUID ai_result_id FK
        VARCHAR report_format
        TEXT human_review_notice
        VARCHAR report_storage_key
        TIMESTAMPTZ generated_at
    }

    UserFeedback {
        UUID feedback_id PK
        UUID report_id FK
        UUID submitted_by_user_id FK
        VARCHAR feedback_category
        TEXT comment_text
        TIMESTAMPTZ created_at
    }

    AuditEvent {
        UUID audit_event_id PK
        TIMESTAMPTZ occurred_at
        UUID actor_user_id FK
        VARCHAR actor_role
        VARCHAR action_type
        VARCHAR target_entity_type
        UUID target_entity_id
        VARCHAR outcome
        VARCHAR client_context
        VARCHAR details_summary
    }

    DatasetProvenance {
        UUID corpus_entry_id PK
        VARCHAR external_doc_code UK
        VARCHAR title
        VARCHAR dataset_category
        VARCHAR source_type
        VARCHAR license_status
        VARCHAR source_url_or_ref
        TEXT indexed_text
        BOOLEAN is_enabled
        UUID added_by_user_id FK
        TIMESTAMPTZ ingested_at
    }
```

---

## 2. Relationship & Cardinality Reference

| Parent Entity | Child / Related Entity | Cardinality | Foreign Key(s) & Semantics |
| :--- | :--- | :---: | :--- |
| `Role` | `User` | `1 : N` | `User.role_id → Role.role_id` (every user holds one primary role). |
| `User` | `UploadedDocument` (Owner) | `1 : N` | `UploadedDocument.owner_user_id → User.user_id` (Student or Faculty uploader). |
| `User` | `UploadedDocument` (Reviewer) | `1 : N` | `UploadedDocument.authorized_reviewer_id → User.user_id` (optional Faculty review access). |
| `UploadedDocument` | `DocumentMetadata` | `1 : 1` | `DocumentMetadata.document_id → UploadedDocument.document_id` (unique FK). |
| `UploadedDocument` | `TextExtractionRecord` | `1 : 1` | `TextExtractionRecord.document_id → UploadedDocument.document_id` (unique FK). |
| `UploadedDocument` | `ProcessingJob` | `1 : N` | `ProcessingJob.document_id → UploadedDocument.document_id` (allows status history & future explicit re-analysis). |
| `User` | `ProcessingJob` | `1 : N` | `ProcessingJob.initiated_by_user_id → User.user_id`. |
| `ProcessingJob` | `PlagiarismResult` | `1 : 1` *(0..1 when failed)* | `PlagiarismResult.job_id → ProcessingJob.job_id` (unique FK). |
| `ProcessingJob` | `AiAssessmentResult` | `1 : 1` *(0..1 when failed)* | `AiAssessmentResult.job_id → ProcessingJob.job_id` (unique FK). |
| `ProcessingJob` | `CombinedReport` | `1 : 1` *(0..1 when failed)* | `CombinedReport.job_id → ProcessingJob.job_id` (unique FK). |
| `PlagiarismResult` | `PlagiarismMatch` | `1 : N` | `PlagiarismMatch.plagiarism_result_id → PlagiarismResult.plagiarism_result_id`. |
| `DatasetProvenance` | `PlagiarismMatch` | `1 : N` | `PlagiarismMatch.corpus_entry_id → DatasetProvenance.corpus_entry_id` (resolves `M : N` link between results and matched corpus sources via `PlagiarismMatch`). |
| `PlagiarismResult` & `AiAssessmentResult` | `CombinedReport` | `1 : 1` | `CombinedReport.plagiarism_result_id` & `CombinedReport.ai_result_id` ensure a single Combined Report merges both assessments. |
| `CombinedReport` | `UserFeedback` | `1 : N` | `UserFeedback.report_id → CombinedReport.report_id`. |
| `User` | `UserFeedback` | `1 : N` | `UserFeedback.submitted_by_user_id → User.user_id`. |
| `User` | `AuditEvent` | `1 : N` *(0..N nullable actor)* | `AuditEvent.actor_user_id → User.user_id` (nullable for anonymous failed logins). |
| `User` (Admin) | `DatasetProvenance` | `1 : N` | `DatasetProvenance.added_by_user_id → User.user_id`. |
