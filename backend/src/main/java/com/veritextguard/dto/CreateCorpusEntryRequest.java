package com.veritextguard.dto;

import com.veritextguard.entity.CorpusSourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCorpusEntryRequest(
        @NotBlank @Size(max = 64) String externalDocCode,
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 64) String datasetCategory,
        @NotNull CorpusSourceType sourceType,
        @NotBlank @Size(max = 128) String licenseStatus,
        @NotBlank @Size(max = 512) String sourceUrlOrRef,
        @NotBlank String indexedText,
        Boolean enabled
) {
}
