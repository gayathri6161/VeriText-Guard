package com.veritextguard.dto;

public record AdminConfigResponse(
        long maxUploadBytes,
        int minWordCount,
        int maxWordCount,
        int retentionDays,
        int orphanGraceMinutes,
        int staleJobTimeoutMinutes,
        int maxFilenameLength,
        long multipartTransportMaxBytes,
        String persistenceMode
) {
}
