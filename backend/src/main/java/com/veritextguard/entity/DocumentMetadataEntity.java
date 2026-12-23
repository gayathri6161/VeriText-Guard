package com.veritextguard.entity;

import java.util.UUID;

public record DocumentMetadataEntity(
        UUID metadataId,
        UUID documentId,
        String documentTitle,
        String courseOrContextTag,
        String originalFilename,
        String declaredExtension,
        String detectedMimeType,
        long fileSizeBytes,
        String languageHint
) {
}
