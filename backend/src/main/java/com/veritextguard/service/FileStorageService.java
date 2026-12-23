package com.veritextguard.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Abstraction for non-executable UUID-keyed document storage.
 */
public interface FileStorageService {

    String store(UUID documentId, String extension, byte[] content, Instant uploadedAt);

    boolean deleteIfExists(String storageKey);

    boolean exists(String storageKey);

    List<StoredFileInfo> listStoredUploadFiles();

    int purgeExpiredStagingFiles(Duration ttl);

    record StoredFileInfo(String storageKey, Instant lastModifiedAt) {
    }
}
