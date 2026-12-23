package com.veritextguard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurable document intake and retention limits (Step 1/3/4 rules).
 */
@ConfigurationProperties(prefix = "app.upload")
public record UploadProperties(
        long maxBytes,
        int maxFilenameLength,
        int retentionDays
) {
    public UploadProperties {
        if (maxBytes <= 0) {
            maxBytes = 10_485_760L;
        }
        if (maxFilenameLength <= 0) {
            maxFilenameLength = 255;
        }
        if (retentionDays <= 0) {
            retentionDays = 180;
        }
    }
}
