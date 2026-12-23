package com.veritextguard.repository;

import com.veritextguard.entity.TextExtractionRecordEntity;

import java.util.Optional;
import java.util.UUID;

public interface TextExtractionRepository {

    TextExtractionRecordEntity save(TextExtractionRecordEntity record);

    Optional<TextExtractionRecordEntity> findByDocumentId(UUID documentId);

    void purgeExtractedTextByDocumentId(UUID documentId);
}
