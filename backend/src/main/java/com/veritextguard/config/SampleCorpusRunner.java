package com.veritextguard.config;

import com.veritextguard.config.CorpusProperties;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.repository.DatasetProvenanceRepository;
import com.veritextguard.repository.UserRepository;
import com.veritextguard.service.AuditService;
import com.veritextguard.service.FileValidationService;
import com.veritextguard.service.TextExtractionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Deterministically seeds the four synthetic reference corpus originals (VTG-ORG-001..004)
 * after BootstrapAdminRunner (@Order(1)) has run and only when an active admin user exists.
 * Reports checksum/content conflicts explicitly instead of silently ignoring mismatched rows.
 */
@Component
@Order(2)
public class SampleCorpusRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleCorpusRunner.class);
    private static final String LICENSE_STATUS = "Synthetic Capstone Test Asset (Permitted Internal/Educational Use)";
    private static final String DATASET_CATEGORY = "plagiarism-originals";

    private static final List<SampleDescriptor> SAMPLE_ORIGINALS = List.of(
            new SampleDescriptor(
                    "VTG-ORG-001",
                    "Supply Chain Resilience Strategies",
                    "vtg-org-001-supply-chain-resilience.txt",
                    "data/sample/plagiarism-originals/vtg-org-001-supply-chain-resilience.txt"
            ),
            new SampleDescriptor(
                    "VTG-ORG-002",
                    "Distributed Consensus & Fault Tolerance",
                    "vtg-org-002-distributed-consensus-raft.txt",
                    "data/sample/plagiarism-originals/vtg-org-002-distributed-consensus-raft.txt"
            ),
            new SampleDescriptor(
                    "VTG-ORG-003",
                    "Microplastics in Freshwater Ecosystems",
                    "vtg-org-003-microplastics-freshwater.txt",
                    "data/sample/plagiarism-originals/vtg-org-003-microplastics-freshwater.txt"
            ),
            new SampleDescriptor(
                    "VTG-ORG-004",
                    "Inclusive & Accessible Web Design",
                    "vtg-org-004-accessible-web-design.txt",
                    "data/sample/plagiarism-originals/vtg-org-004-accessible-web-design.txt"
            )
    );

    private final CorpusProperties corpusProperties;
    private final UserRepository userRepository;
    private final DatasetProvenanceRepository corpusRepository;
    private final AuditService auditService;

    public SampleCorpusRunner(
            CorpusProperties corpusProperties,
            UserRepository userRepository,
            DatasetProvenanceRepository corpusRepository,
            AuditService auditService
    ) {
        this.corpusProperties = corpusProperties;
        this.userRepository = userRepository;
        this.corpusRepository = corpusRepository;
        this.auditService = auditService;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedSampleCorpus();
    }

    public SeedSummary seedSampleCorpus() {
        if (!corpusProperties.seedSampleEnabled()) {
            return new SeedSummary(0, 0, List.of(), "DISABLED");
        }

        try {
            Optional<UUID> adminIdOpt = userRepository.findFirstActiveAdminId();
            if (adminIdOpt.isEmpty()) {
                log.info("Sample corpus seeding skipped: no active administrator exists yet.");
                return new SeedSummary(0, 0, List.of(), "NO_ACTIVE_ADMIN");
            }
            UUID adminId = adminIdOpt.get();

            Path sampleDirectory = resolveSampleDirectory();
            if (sampleDirectory == null) {
                log.warn("Sample corpus directory could not be located; skipping VTG-ORG seeding.");
                return new SeedSummary(0, 0, List.of(), "SAMPLE_DIR_NOT_FOUND");
            }

            int inserted = 0;
            int unchanged = 0;
            List<String> conflicts = new ArrayList<>();

            for (SampleDescriptor sample : SAMPLE_ORIGINALS) {
                Path filePath = sampleDirectory.resolve(sample.filename()).normalize();
                if (!Files.isRegularFile(filePath)) {
                    String msg = "Missing expected sample corpus file: " + filePath;
                    log.error(msg);
                    conflicts.add(sample.externalDocCode() + ": " + msg);
                    continue;
                }

                String rawText = Files.readString(filePath, StandardCharsets.UTF_8);
                String normalizedExpected = TextExtractionService.normalizeText(rawText);
                String expectedChecksum = FileValidationService.computeSha256Hex(
                        normalizedExpected.getBytes(StandardCharsets.UTF_8)
                );

                Optional<DatasetProvenanceEntity> existingOpt =
                        corpusRepository.findByExternalDocCode(sample.externalDocCode());

                if (existingOpt.isPresent()) {
                    DatasetProvenanceEntity existing = existingOpt.get();
                    String normalizedExisting = TextExtractionService.normalizeText(existing.indexedText());
                    String existingChecksum = FileValidationService.computeSha256Hex(
                            normalizedExisting.getBytes(StandardCharsets.UTF_8)
                    );

                    if (!expectedChecksum.equals(existingChecksum)
                            || existing.sourceType() != CorpusSourceType.SYNTHETIC) {
                        String conflictMsg = "Sample corpus conflict for " + sample.externalDocCode()
                                + ": existing entry differs in content checksum or sourceType (expected="
                                + expectedChecksum + ", actual=" + existingChecksum
                                + ", sourceType=" + existing.sourceType() + ").";
                        log.error(conflictMsg);
                        conflicts.add(conflictMsg);
                        auditService.recordEvent(
                                adminId,
                                "ROLE_ADMIN",
                                "CORPUS_SEED_CONFLICT",
                                "DatasetProvenance",
                                existing.corpusEntryId(),
                                "FAILURE",
                                null,
                                conflictMsg
                        );
                    } else {
                        unchanged++;
                    }
                    continue;
                }

                DatasetProvenanceEntity entity = new DatasetProvenanceEntity(
                        UUID.randomUUID(),
                        sample.externalDocCode(),
                        sample.title(),
                        DATASET_CATEGORY,
                        CorpusSourceType.SYNTHETIC,
                        LICENSE_STATUS,
                        sample.sourceRef(),
                        normalizedExpected,
                        true,
                        adminId,
                        Instant.now()
                );
                corpusRepository.save(entity);
                inserted++;
                auditService.recordEvent(
                        adminId,
                        "ROLE_ADMIN",
                        "CORPUS_SAMPLE_SEEDED",
                        "DatasetProvenance",
                        entity.corpusEntryId(),
                        "SUCCESS",
                        null,
                        "Seeded synthetic reference corpus entry " + sample.externalDocCode()
                );
            }

            if (inserted > 0) {
                log.info("Seeded {} synthetic reference corpus entries (unchanged={}, conflicts={}).",
                        inserted, unchanged, conflicts.size());
            }
            return new SeedSummary(inserted, unchanged, List.copyOf(conflicts), "COMPLETED");
        } catch (DataAccessException | IOException ex) {
            log.warn("Sample corpus seeding deferred due to startup environment unavailability: {}", ex.getMessage());
            return new SeedSummary(0, 0, List.of(), "DEFERRED");
        }
    }

    private Path resolveSampleDirectory() {
        if (StringUtils.hasText(corpusProperties.sampleDir())) {
            Path configured = Path.of(corpusProperties.sampleDir()).toAbsolutePath().normalize();
            if (Files.isDirectory(configured)) {
                return configured;
            }
        }
        Path rootCandidate = Path.of("data", "sample", "plagiarism-originals").toAbsolutePath().normalize();
        if (Files.isDirectory(rootCandidate)) {
            return rootCandidate;
        }
        Path backendRelative = Path.of("..", "data", "sample", "plagiarism-originals").toAbsolutePath().normalize();
        if (Files.isDirectory(backendRelative)) {
            return backendRelative;
        }
        return null;
    }

    private record SampleDescriptor(String externalDocCode, String title, String filename, String sourceRef) {
    }

    public record SeedSummary(int insertedCount, int unchangedCount, List<String> conflicts, String status) {
    }
}
