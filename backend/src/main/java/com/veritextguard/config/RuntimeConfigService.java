package com.veritextguard.config;

import com.veritextguard.dto.AdminConfigResponse;
import com.veritextguard.dto.UpdateAdminConfigRequest;
import com.veritextguard.exception.ApiException;
import com.veritextguard.security.VeriTextUserPrincipal;
import com.veritextguard.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe, atomic in-memory runtime configuration store initialized from application.yml.
 *
 * <p>NOTE (Step 8 Decision 1 - Option A): Keeps V001/V002 schema untouched; updates apply
 * immediately to subsequent operations (retention updates apply to new uploads only) and
 * reset to application.yml defaults on backend restart.
 */
@Service
public class RuntimeConfigService {

    public static final String PERSISTENCE_MODE = "IN_MEMORY_RUNTIME_RESETS_ON_RESTART";

    private final long multipartTransportMaxBytes;
    private final int maxFilenameLength;
    private final AtomicReference<RuntimeConfigSnapshot> snapshotRef;
    private final AuditService auditService;

    @Autowired
    public RuntimeConfigService(
            UploadProperties uploadProperties,
            AnalysisProperties analysisProperties,
            StorageProperties storageProperties,
            AuditService auditService,
            @Value("${spring.servlet.multipart.max-file-size:15MB}") DataSize multipartMaxFileSize
    ) {
        this.multipartTransportMaxBytes = Math.max(1024L, multipartMaxFileSize.toBytes());
        this.maxFilenameLength = uploadProperties.maxFilenameLength();
        this.auditService = auditService;

        long initialMaxUpload = Math.min(uploadProperties.maxBytes(), this.multipartTransportMaxBytes);
        this.snapshotRef = new AtomicReference<>(new RuntimeConfigSnapshot(
                initialMaxUpload,
                analysisProperties.minWordCount(),
                analysisProperties.maxWordCount(),
                uploadProperties.retentionDays(),
                storageProperties.orphanGraceMinutes(),
                analysisProperties.staleJobTimeoutMinutes()
        ));
    }

    /**
     * Standalone constructor for unit tests without a Spring container.
     */
    public static RuntimeConfigService fromProperties(
            UploadProperties uploadProperties,
            AnalysisProperties analysisProperties,
            StorageProperties storageProperties
    ) {
        return new RuntimeConfigService(
                uploadProperties,
                analysisProperties,
                storageProperties,
                null,
                DataSize.ofBytes(Math.max(uploadProperties.maxBytes(), 15L * 1024L * 1024L))
        );
    }

    public RuntimeConfigSnapshot getSnapshot() {
        return snapshotRef.get();
    }

    public long getMultipartTransportMaxBytes() {
        return multipartTransportMaxBytes;
    }

    public AdminConfigResponse getConfigResponse() {
        return toResponse(snapshotRef.get());
    }

    public AdminConfigResponse updateConfig(
            UpdateAdminConfigRequest requestDto,
            VeriTextUserPrincipal adminUser,
            HttpServletRequest httpRequest
    ) {
        Map<String, Object> errors = new LinkedHashMap<>();

        if (requestDto.maxUploadBytes() < 1024L || requestDto.maxUploadBytes() > multipartTransportMaxBytes) {
            errors.put(
                    "maxUploadBytes",
                    "must be between 1024 bytes and Spring multipart transport limit (" + multipartTransportMaxBytes + " bytes)"
            );
        }
        if (requestDto.minWordCount() < 1 || requestDto.minWordCount() > 10_000) {
            errors.put("minWordCount", "must be between 1 and 10000 words");
        }
        if (requestDto.maxWordCount() < 2 || requestDto.maxWordCount() > 500_000) {
            errors.put("maxWordCount", "must be between 2 and 500000 words");
        }
        if (requestDto.minWordCount() >= requestDto.maxWordCount()) {
            errors.put("minWordCount", "must be strictly less than maxWordCount");
        }
        if (requestDto.retentionDays() < 1 || requestDto.retentionDays() > 3650) {
            errors.put("retentionDays", "must be between 1 and 3650 days");
        }
        if (requestDto.orphanGraceMinutes() < 1 || requestDto.orphanGraceMinutes() > 10_080) {
            errors.put("orphanGraceMinutes", "must be between 1 and 10080 minutes");
        }
        if (requestDto.staleJobTimeoutMinutes() < 1 || requestDto.staleJobTimeoutMinutes() > 1440) {
            errors.put("staleJobTimeoutMinutes", "must be between 1 and 1440 minutes");
        }

        if (!errors.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_VALIDATION_FAILED",
                    "Runtime configuration validation failed.",
                    errors
            );
        }

        RuntimeConfigSnapshot next = new RuntimeConfigSnapshot(
                requestDto.maxUploadBytes(),
                requestDto.minWordCount(),
                requestDto.maxWordCount(),
                requestDto.retentionDays(),
                requestDto.orphanGraceMinutes(),
                requestDto.staleJobTimeoutMinutes()
        );
        snapshotRef.set(next);

        if (auditService != null && adminUser != null) {
            auditService.recordEvent(
                    adminUser.getUserId(),
                    adminUser.getRoleName().name(),
                    "CONFIG_UPDATED",
                    "RuntimeConfig",
                    null,
                    "SUCCESS",
                    httpRequest,
                    "Updated runtime config: maxUploadBytes=" + next.maxUploadBytes()
                            + ", wordBounds=" + next.minWordCount() + ".." + next.maxWordCount()
                            + ", retentionDays=" + next.retentionDays()
                            + ", orphanGraceMinutes=" + next.orphanGraceMinutes()
                            + ", staleJobTimeoutMinutes=" + next.staleJobTimeoutMinutes()
            );
        }

        return toResponse(next);
    }

    private AdminConfigResponse toResponse(RuntimeConfigSnapshot s) {
        return new AdminConfigResponse(
                s.maxUploadBytes(),
                s.minWordCount(),
                s.maxWordCount(),
                s.retentionDays(),
                s.orphanGraceMinutes(),
                s.staleJobTimeoutMinutes(),
                maxFilenameLength,
                multipartTransportMaxBytes,
                PERSISTENCE_MODE
        );
    }

    public record RuntimeConfigSnapshot(
            long maxUploadBytes,
            int minWordCount,
            int maxWordCount,
            int retentionDays,
            int orphanGraceMinutes,
            int staleJobTimeoutMinutes
    ) {
    }
}
