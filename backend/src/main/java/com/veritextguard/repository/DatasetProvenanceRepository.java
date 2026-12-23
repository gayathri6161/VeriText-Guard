package com.veritextguard.repository;

import com.veritextguard.dto.PagedResponse;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DatasetProvenanceRepository {

    DatasetProvenanceEntity save(DatasetProvenanceEntity entry);

    Optional<DatasetProvenanceEntity> findById(UUID corpusEntryId);

    Optional<DatasetProvenanceEntity> findByExternalDocCode(String externalDocCode);

    List<DatasetProvenanceEntity> findAllEnabled();

    long countEnabled();

    PagedResponse<DatasetProvenanceEntity> findPaged(
            CorpusSourceType sourceType,
            Boolean enabledOnly,
            String search,
            int page,
            int size
    );

    boolean updateEnabledStatus(UUID corpusEntryId, boolean enabled);
}
