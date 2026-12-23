package com.veritextguard.entity;

/**
 * Document validation lifecycle matching V001 chk_uploaded_documents_validation_status.
 */
public enum ValidationStatus {
    UPLOADED,
    VALIDATING,
    VALIDATED,
    VALIDATION_FAILED,
    DELETED
}
