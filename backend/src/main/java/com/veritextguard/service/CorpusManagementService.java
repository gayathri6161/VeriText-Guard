package com.veritextguard.service;

import com.veritextguard.dto.CorpusEntryResponse;
import com.veritextguard.dto.CreateCorpusEntryRequest;
import com.veritextguard.dto.PagedResponse;
import com.veritextguard.dto.UpdateCorpusEntryRequest;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.exception.ApiException;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.security.VeriTextUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Administrator-only management of verified reference corpus provenance entries.
 */
@Service
public class CorpusManagementService {

    private final DatasetProvenanceRepository corpusRepository;
    private final AuditService auditService;

    public CorpusManagementService(
            DatasetProvenanceRepository corpusRepository,
            AuditService auditService
    ) {
        this.corpusRepository = corpusRepository;
        this.auditService = auditService;
    }

    public PagedResponse<CorpusEntryResponse> listCorpusEntries(
            CorpusSourceType sourceType,
            Boolean enabledOnly,
            String search,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PagedResponse<DatasetProvenanceEntity> raw = corpusRepository.findPaged(
                sourceType, enabledOnly, search, safePage, safeSize
        );
        List<CorpusEntryResponse> mapped = raw.content().stream()
                .map(this::toResponse)
                .toList();
        return new PagedResponse<>(mapped, raw.page(), raw.size(), raw.totalElements(), raw.totalPages());
    }

    public CorpusEntryResponse createCorpusEntry(
            VeriTextUserPrincipal adminUser,
            CreateCorpusEntryRequest requestDto,
            HttpServletRequest request
    ) {
        String code = requestDto.externalDocCode().trim();
        if (corpusRepository.findByExternalDocCode(code).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR_CORPUS_CODE_EXISTS",
                    "A reference corpus entry with externalDocCode '" + code + "' already exists."
            );
        }

        String normalizedText = TextExtractionService.normalizeText(requestDto.indexedText());
        if (normalizedText.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_VALIDATION_FAILED",
                    "Indexed corpus text must not be empty.",
                    Map.of("indexedText", "must contain readable text")
            );
        }

        boolean enabled = requestDto.enabled() == null || requestDto.enabled();
        DatasetProvenanceEntity entity = new DatasetProvenanceEntity(
                UUID.randomUUID(),
                code,
                requestDto.title().trim(),
                requestDto.datasetCategory().trim(),
                requestDto.sourceType(),
                requestDto.licenseStatus().trim(),
                requestDto.sourceUrlOrRef().trim(),
                normalizedText,
                enabled,
                adminUser.getUserId(),
                Instant.now()
        );
        corpusRepository.save(entity);

        auditService.recordEvent(
                adminUser.getUserId(),
                adminUser.getRoleName().name(),
                "CORPUS_ENTRY_CREATED",
                "DatasetProvenance",
                entity.corpusEntryId(),
                "SUCCESS",
                request,
                "Created corpus entry " + code + " (" + entity.sourceType().name() + ")"
        );

        return toResponse(entity);
    }

    public CorpusEntryResponse updateCorpusEntryStatus(
            VeriTextUserPrincipal adminUser,
            UUID corpusEntryId,
            UpdateCorpusEntryRequest requestDto,
            HttpServletRequest request
    ) {
        DatasetProvenanceEntity existing = corpusRepository.findById(corpusEntryId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR_CORPUS_ENTRY_NOT_FOUND",
                        "Reference corpus entry not found."
                ));

        boolean enabled = Boolean.TRUE.equals(requestDto.enabled());
        corpusRepository.updateEnabledStatus(corpusEntryId, enabled);

        auditService.recordEvent(
                adminUser.getUserId(),
                adminUser.getRoleName().name(),
                "CORPUS_ENTRY_UPDATED",
                "DatasetProvenance",
                corpusEntryId,
                "SUCCESS",
                request,
                (enabled ? "Enabled" : "Disabled") + " corpus entry " + existing.externalDocCode()
        );

        DatasetProvenanceEntity updated = new DatasetProvenanceEntity(
                existing.corpusEntryId(),
                existing.externalDocCode(),
                existing.title(),
                existing.datasetCategory(),
                existing.sourceType(),
                existing.licenseStatus(),
                existing.sourceUrlOrRef(),
                existing.indexedText(),
                enabled,
                existing.addedByUserId(),
                existing.ingestedAt()
        );
        return toResponse(updated);
    }

    private CorpusEntryResponse toResponse(DatasetProvenanceEntity entry) {
        return new CorpusEntryResponse(
                entry.corpusEntryId(),
                entry.externalDocCode(),
                entry.title(),
                entry.datasetCategory(),
                entry.sourceType(),
                entry.licenseStatus(),
                entry.sourceUrlOrRef(),
                entry.enabled(),
                entry.addedByUserId(),
                entry.ingestedAt()
        );
    }
}
