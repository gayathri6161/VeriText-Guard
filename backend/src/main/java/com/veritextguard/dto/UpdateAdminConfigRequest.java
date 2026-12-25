package com.veritextguard.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateAdminConfigRequest(
        @NotNull Long maxUploadBytes,
        @NotNull Integer minWordCount,
        @NotNull Integer maxWordCount,
        @NotNull Integer retentionDays,
        @NotNull Integer orphanGraceMinutes,
        @NotNull Integer staleJobTimeoutMinutes
) {
}
