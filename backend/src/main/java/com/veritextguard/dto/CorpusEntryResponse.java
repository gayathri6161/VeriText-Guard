package com.veritextguard.dto;

import com.veritextguard.entity.CorpusSourceType;

import java.time.Instant;
import java.util.UUID;

public record CorpusEntryResponse(
        UUID corpusEntryId,
        String externalDocCode,
        String title,
        String datasetCategory,
        CorpusSourceType sourceType,
        String licenseStatus,
        String sourceUrlOrRef,
        boolean enabled,
        UUID addedByUserId,
        Instant ingestedAt
) {
}
