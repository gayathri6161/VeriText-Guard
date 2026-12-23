package com.veritextguard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Filesystem storage properties for non-executable UUID document persistence.
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String rootDir,
        int stagingTtlMinutes,
        int orphanGraceMinutes,
        long reconciliationIntervalMs
) {
    public StorageProperties {
        if (rootDir == null || rootDir.isBlank()) {
            rootDir = "./var/veritext-storage";
        }
        if (stagingTtlMinutes <= 0) {
            stagingTtlMinutes = 60;
        }
        if (orphanGraceMinutes <= 0) {
            orphanGraceMinutes = 60;
        }
        if (reconciliationIntervalMs <= 0L) {
            reconciliationIntervalMs = 3_600_000L;
        }
    }
}
