package com.veritextguard.repository;

import com.veritextguard.entity.DocumentMetadataEntity;

import java.util.Optional;
import java.util.UUID;

public interface DocumentMetadataRepository {

    DocumentMetadataEntity save(DocumentMetadataEntity metadata);

    Optional<DocumentMetadataEntity> findByDocumentId(UUID documentId);
}
