-- ==============================================================================
-- VeriText Guard - V001 Initial PostgreSQL Schema
-- ==============================================================================
-- Implements the 13 approved ER entities from docs/design/er-diagram.md and
-- docs/design/database-design.md, including the Step 6 approved REJECTED
-- status on users.account_status.
--
-- Target database: veritext_guard_dev
-- ==============================================================================

-- 1. Role
CREATE TABLE IF NOT EXISTS roles (
    role_id     UUID PRIMARY KEY,
    role_name   VARCHAR(32)  NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL,
    CONSTRAINT chk_roles_role_name
        CHECK (role_name IN ('ROLE_STUDENT', 'ROLE_FACULTY', 'ROLE_ADMIN'))
);

-- 2. User
CREATE TABLE IF NOT EXISTS users (
    user_id        UUID PRIMARY KEY,
    email          VARCHAR(255) NOT NULL UNIQUE,
    full_name      VARCHAR(120) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    role_id        UUID         NOT NULL REFERENCES roles (role_id),
    account_status VARCHAR(32)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_users_account_status
        CHECK (account_status IN ('PENDING_APPROVAL', 'ACTIVE', 'REJECTED', 'DEACTIVATED'))
);

CREATE INDEX IF NOT EXISTS idx_users_email ON users (email);
CREATE INDEX IF NOT EXISTS idx_users_account_status ON users (account_status);
CREATE INDEX IF NOT EXISTS idx_users_role_id ON users (role_id);

-- 3. UploadedDocument
CREATE TABLE IF NOT EXISTS uploaded_documents (
    document_id            UUID PRIMARY KEY,
    owner_user_id          UUID         NOT NULL REFERENCES users (user_id),
    authorized_reviewer_id UUID         REFERENCES users (user_id),
    storage_key            VARCHAR(512) NOT NULL,
    sha256_checksum        CHAR(64)     NOT NULL,
    validation_status      VARCHAR(32)  NOT NULL,
    retention_expires_at   TIMESTAMPTZ  NOT NULL,
    uploaded_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMPTZ,
    CONSTRAINT chk_uploaded_documents_validation_status
        CHECK (validation_status IN ('UPLOADED', 'VALIDATING', 'VALIDATED', 'VALIDATION_FAILED', 'DELETED'))
);

CREATE INDEX IF NOT EXISTS idx_uploaded_documents_owner_uploaded
    ON uploaded_documents (owner_user_id, uploaded_at DESC);
CREATE INDEX IF NOT EXISTS idx_uploaded_documents_reviewer_uploaded
    ON uploaded_documents (authorized_reviewer_id, uploaded_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uq_uploaded_documents_owner_sha256_active
    ON uploaded_documents (owner_user_id, sha256_checksum)
    WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_uploaded_documents_retention_expires
    ON uploaded_documents (retention_expires_at);

-- 4. DocumentMetadata
CREATE TABLE IF NOT EXISTS document_metadata (
    metadata_id           UUID PRIMARY KEY,
    document_id           UUID         NOT NULL UNIQUE REFERENCES uploaded_documents (document_id) ON DELETE CASCADE,
    document_title        VARCHAR(200) NOT NULL,
    course_or_context_tag VARCHAR(80),
    original_filename     VARCHAR(255) NOT NULL,
    declared_extension    VARCHAR(16)  NOT NULL,
    detected_mime_type    VARCHAR(128) NOT NULL,
    file_size_bytes       BIGINT       NOT NULL,
    language_hint         VARCHAR(16),
    CONSTRAINT chk_document_metadata_extension
        CHECK (declared_extension IN ('txt', 'pdf', 'docx')),
    CONSTRAINT chk_document_metadata_file_size
        CHECK (file_size_bytes > 0)
);

-- 5. TextExtractionRecord
CREATE TABLE IF NOT EXISTS text_extraction_records (
    extraction_id     UUID PRIMARY KEY,
    document_id       UUID        NOT NULL UNIQUE REFERENCES uploaded_documents (document_id) ON DELETE CASCADE,
    extracted_text    TEXT,
    word_count        INTEGER     NOT NULL,
    character_count   INTEGER     NOT NULL,
    extraction_status VARCHAR(32) NOT NULL,
    extraction_method VARCHAR(64) NOT NULL,
    error_detail      VARCHAR(500),
    extracted_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_text_extraction_status
        CHECK (extraction_status IN ('SUCCESS', 'FAILED_NO_TEXT', 'FAILED_CORRUPTED', 'FAILED_TOO_SHORT')),
    CONSTRAINT chk_text_extraction_counts
        CHECK (word_count >= 0 AND character_count >= 0)
);

-- 6. ProcessingJob
CREATE TABLE IF NOT EXISTS processing_jobs (
    job_id               UUID PRIMARY KEY,
    document_id          UUID        NOT NULL REFERENCES uploaded_documents (document_id) ON DELETE CASCADE,
    initiated_by_user_id UUID        NOT NULL REFERENCES users (user_id),
    job_status           VARCHAR(32) NOT NULL,
    failure_code         VARCHAR(64),
    failure_message      VARCHAR(500),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    started_at           TIMESTAMPTZ,
    completed_at         TIMESTAMPTZ,
    duration_ms          BIGINT,
    CONSTRAINT chk_processing_jobs_status
        CHECK (job_status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),
    CONSTRAINT chk_processing_jobs_duration
        CHECK (duration_ms IS NULL OR duration_ms >= 0)
);

CREATE INDEX IF NOT EXISTS idx_processing_jobs_status_created
    ON processing_jobs (job_status, created_at DESC);

-- 7. DatasetProvenance
CREATE TABLE IF NOT EXISTS dataset_provenance (
    corpus_entry_id   UUID PRIMARY KEY,
    external_doc_code VARCHAR(64)  NOT NULL UNIQUE,
    title             VARCHAR(255) NOT NULL,
    dataset_category  VARCHAR(64)  NOT NULL,
    source_type       VARCHAR(64)  NOT NULL,
    license_status    VARCHAR(128) NOT NULL,
    source_url_or_ref VARCHAR(512) NOT NULL,
    indexed_text      TEXT         NOT NULL,
    is_enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    added_by_user_id  UUID         REFERENCES users (user_id),
    ingested_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_dataset_provenance_source_type
        CHECK (source_type IN ('PUBLIC_DOMAIN', 'OPEN_LICENSE', 'SYNTHETIC', 'EXPLICITLY_CONSENTED'))
);

CREATE INDEX IF NOT EXISTS idx_dataset_provenance_enabled
    ON dataset_provenance (is_enabled);

-- 8. PlagiarismResult
CREATE TABLE IF NOT EXISTS plagiarism_results (
    plagiarism_result_id   UUID PRIMARY KEY,
    job_id                 UUID          NOT NULL UNIQUE REFERENCES processing_jobs (job_id) ON DELETE CASCADE,
    overall_similarity_pct NUMERIC(5, 2) NOT NULL,
    similarity_band        VARCHAR(32)   NOT NULL,
    corpus_doc_count       INTEGER       NOT NULL,
    corpus_scope_notice    TEXT          NOT NULL,
    algorithm_version      VARCHAR(32)   NOT NULL,
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_plagiarism_results_pct
        CHECK (overall_similarity_pct >= 0.00 AND overall_similarity_pct <= 100.00),
    CONSTRAINT chk_plagiarism_results_band
        CHECK (similarity_band IN ('NONE_DETECTED', 'LOW_SIMILARITY', 'MODERATE_SIMILARITY', 'HIGH_SIMILARITY')),
    CONSTRAINT chk_plagiarism_results_corpus_count
        CHECK (corpus_doc_count >= 0)
);

-- 9. PlagiarismMatch
CREATE TABLE IF NOT EXISTS plagiarism_matches (
    match_id               UUID PRIMARY KEY,
    plagiarism_result_id   UUID          NOT NULL REFERENCES plagiarism_results (plagiarism_result_id) ON DELETE CASCADE,
    corpus_entry_id        UUID          NOT NULL REFERENCES dataset_provenance (corpus_entry_id),
    match_similarity_pct   NUMERIC(5, 2) NOT NULL,
    submitted_start_offset INTEGER       NOT NULL,
    submitted_end_offset   INTEGER       NOT NULL,
    matched_excerpt        TEXT          NOT NULL,
    CONSTRAINT chk_plagiarism_matches_pct
        CHECK (match_similarity_pct >= 0.00 AND match_similarity_pct <= 100.00),
    CONSTRAINT chk_plagiarism_matches_offsets
        CHECK (submitted_start_offset >= 0 AND submitted_end_offset > submitted_start_offset)
);

CREATE INDEX IF NOT EXISTS idx_plagiarism_matches_result_id
    ON plagiarism_matches (plagiarism_result_id);

-- 10. AiAssessmentResult
CREATE TABLE IF NOT EXISTS ai_assessment_results (
    ai_result_id             UUID PRIMARY KEY,
    job_id                   UUID          NOT NULL UNIQUE REFERENCES processing_jobs (job_id) ON DELETE CASCADE,
    ai_likelihood_score      NUMERIC(5, 2) NOT NULL,
    likelihood_band          VARCHAR(32)   NOT NULL,
    signal_breakdown         JSONB         NOT NULL,
    probabilistic_disclaimer TEXT          NOT NULL,
    model_version            VARCHAR(32)   NOT NULL,
    created_at               TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ai_assessment_score
        CHECK (ai_likelihood_score >= 0.00 AND ai_likelihood_score <= 100.00),
    CONSTRAINT chk_ai_assessment_band
        CHECK (likelihood_band IN ('LOW_LIKELIHOOD', 'MODERATE_LIKELIHOOD', 'ELEVATED_LIKELIHOOD'))
);

-- 11. CombinedReport
CREATE TABLE IF NOT EXISTS combined_reports (
    report_id            UUID PRIMARY KEY,
    job_id               UUID        NOT NULL UNIQUE REFERENCES processing_jobs (job_id) ON DELETE CASCADE,
    plagiarism_result_id UUID        NOT NULL REFERENCES plagiarism_results (plagiarism_result_id),
    ai_result_id         UUID        NOT NULL REFERENCES ai_assessment_results (ai_result_id),
    report_format        VARCHAR(16) NOT NULL,
    human_review_notice  TEXT        NOT NULL,
    report_storage_key   VARCHAR(512),
    generated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_combined_reports_format
        CHECK (report_format IN ('PDF', 'HTML', 'JSON'))
);

-- 12. UserFeedback
CREATE TABLE IF NOT EXISTS user_feedback (
    feedback_id          UUID PRIMARY KEY,
    report_id            UUID        NOT NULL REFERENCES combined_reports (report_id) ON DELETE CASCADE,
    submitted_by_user_id UUID        NOT NULL REFERENCES users (user_id),
    feedback_category    VARCHAR(32) NOT NULL,
    comment_text         TEXT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_user_feedback_category
        CHECK (feedback_category IN ('HELPFUL', 'FALSE_POSITIVE_CONCERN', 'CORPUS_GAP', 'HUMAN_REVIEW_NOTE'))
);

-- 13. AuditEvent
CREATE TABLE IF NOT EXISTS audit_events (
    audit_event_id     UUID PRIMARY KEY,
    occurred_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    actor_user_id      UUID        REFERENCES users (user_id),
    actor_role         VARCHAR(32) NOT NULL,
    action_type        VARCHAR(64) NOT NULL,
    target_entity_type VARCHAR(64),
    target_entity_id   UUID,
    outcome            VARCHAR(16) NOT NULL,
    client_context     VARCHAR(128),
    details_summary    VARCHAR(500),
    CONSTRAINT chk_audit_events_actor_role
        CHECK (actor_role IN ('ROLE_STUDENT', 'ROLE_FACULTY', 'ROLE_ADMIN', 'ANONYMOUS')),
    CONSTRAINT chk_audit_events_outcome
        CHECK (outcome IN ('SUCCESS', 'DENIED', 'FAILURE'))
);

CREATE INDEX IF NOT EXISTS idx_audit_events_occurred_at
    ON audit_events (occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_events_actor_occurred
    ON audit_events (actor_user_id, occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_events_action_type
    ON audit_events (action_type);
