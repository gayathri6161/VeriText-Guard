package com.veritextguard.entity;

import java.time.Instant;
import java.util.UUID;

public record DatasetProvenanceEntity(
        UUID corpusEntryId,
        String externalDocCode,
        String title,
        String datasetCategory,
        CorpusSourceType sourceType,
        String licenseStatus,
        String sourceUrlOrRef,
        String indexedText,
        boolean enabled,
        UUID addedByUserId,
        Instant ingestedAt
) {
}
