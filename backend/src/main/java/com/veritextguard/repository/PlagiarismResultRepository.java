package com.veritextguard.repository;

import com.veritextguard.entity.PlagiarismMatchEntity;
import com.veritextguard.entity.PlagiarismResultEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlagiarismResultRepository {

    PlagiarismResultEntity saveResult(PlagiarismResultEntity result);

    void saveMatches(List<PlagiarismMatchEntity> matches);

    Optional<PlagiarismResultEntity> findByJobId(UUID jobId);

    Optional<PlagiarismResultEntity> findById(UUID plagiarismResultId);

    List<PlagiarismMatchDetail> findMatchesWithSourceByResultId(UUID plagiarismResultId);

    void purgeMatchedExcerptsByDocumentId(UUID documentId);

    record PlagiarismMatchDetail(
            UUID matchId,
            UUID corpusEntryId,
            String externalDocCode,
            String sourceTitle,
            BigDecimal matchSimilarityPct,
            int submittedStartOffset,
            int submittedEndOffset,
            String matchedExcerpt
    ) {
    }
}
