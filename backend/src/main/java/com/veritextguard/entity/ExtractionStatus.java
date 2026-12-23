package com.veritextguard.entity;

/**
 * Text extraction status matching V001 chk_text_extraction_status.
 */
public enum ExtractionStatus {
    SUCCESS,
    FAILED_NO_TEXT,
    FAILED_CORRUPTED,
    FAILED_TOO_SHORT
}
