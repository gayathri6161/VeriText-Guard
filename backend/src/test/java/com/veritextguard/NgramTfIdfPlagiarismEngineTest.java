package com.veritextguard;

import com.veritextguard.config.AnalysisProperties;
import com.veritextguard.entity.CorpusSourceType;
import com.veritextguard.entity.DatasetProvenanceEntity;
import com.veritextguard.entity.SimilarityBand;
import com.veritextguard.exception.ApiException;
import com.veritextguard.service.TextExtractionService;
import com.veritextguard.service.detection.NgramTfIdfPlagiarismEngine;
import com.veritextguard.service.detection.PlagiarismDetectionEngine;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NgramTfIdfPlagiarismEngineTest {

    private final NgramTfIdfPlagiarismEngine engine = new NgramTfIdfPlagiarismEngine(
            new AnalysisProperties(50, 50_000, 15, null, null, null)
    );

    private static List<DatasetProvenanceEntity> loadSampleOriginals() throws Exception {
        Path dir = Path.of("..", "data", "sample", "plagiarism-originals");
        UUID org1 = UUID.randomUUID();
        UUID org2 = UUID.randomUUID();
        return List.of(
                new DatasetProvenanceEntity(
                        org1,
                        "VTG-ORG-001",
                        "Supply Chain Resilience Strategies",
                        "plagiarism-originals",
                        CorpusSourceType.SYNTHETIC,
                        "Synthetic",
                        "data/sample/plagiarism-originals/vtg-org-001-supply-chain-resilience.txt",
                        TextExtractionService.normalizeText(Files.readString(
                                dir.resolve("vtg-org-001-supply-chain-resilience.txt"), StandardCharsets.UTF_8)),
                        true,
                        null,
                        Instant.now()
                ),
                new DatasetProvenanceEntity(
                        org2,
                        "VTG-ORG-002",
                        "Distributed Consensus & Fault Tolerance",
                        "plagiarism-originals",
                        CorpusSourceType.SYNTHETIC,
                        "Synthetic",
                        "data/sample/plagiarism-originals/vtg-org-002-distributed-consensus-raft.txt",
                        TextExtractionService.normalizeText(Files.readString(
                                dir.resolve("vtg-org-002-distributed-consensus-raft.txt"), StandardCharsets.UTF_8)),
                        true,
                        null,
                        Instant.now()
                )
        );
    }

    @Test
    void rejectsEmptyCorpusWithoutReturningZeroPercentResult() {
        assertThatThrownBy(() -> engine.analyze("Sample text for verification check.", List.of()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getErrorCode()).isEqualTo("ERR_CORPUS_UNAVAILABLE"));
    }

    @Test
    void detectsDirectAndPartialMatchesAndLeavesUnrelatedHumanTextClean() throws Exception {
        List<DatasetProvenanceEntity> corpus = loadSampleOriginals();

        String directCopy = TextExtractionService.normalizeText(Files.readString(
                Path.of("..", "data", "sample", "plagiarism-copied", "vtg-cpy-001-supply-chain-direct-copy.txt"),
                StandardCharsets.UTF_8
        ));
        PlagiarismDetectionEngine.PlagiarismComputation directRes = engine.analyze(directCopy, corpus);
        assertThat(directRes.overallSimilarityPct().doubleValue()).isGreaterThanOrEqualTo(50.0);
        assertThat(directRes.similarityBand()).isEqualTo(SimilarityBand.HIGH_SIMILARITY);
        assertThat(directRes.corpusDocCount()).isEqualTo(2);
        assertThat(directRes.corpusScopeNotice()).contains("does not represent an internet-wide search");
        assertThat(directRes.matches()).isNotEmpty();
        assertThat(directRes.matches())
                .allSatisfy(m -> assertThat(m.submittedEndOffset()).isGreaterThan(m.submittedStartOffset()));

        String partialCopy = TextExtractionService.normalizeText(Files.readString(
                Path.of("..", "data", "sample", "plagiarism-copied", "vtg-cpy-002-consensus-partial-copy.txt"),
                StandardCharsets.UTF_8
        ));
        PlagiarismDetectionEngine.PlagiarismComputation partialRes = engine.analyze(partialCopy, corpus);
        assertThat(partialRes.overallSimilarityPct().doubleValue()).isGreaterThan(10.0);
        assertThat(partialRes.matches()).anyMatch(m -> m.corpusEntryId().equals(corpus.get(1).corpusEntryId()));

        String unrelated = TextExtractionService.normalizeText(Files.readString(
                Path.of("..", "data", "sample", "human-written", "vtg-hum-001-urban-heat-islands.txt"),
                StandardCharsets.UTF_8
        ));
        PlagiarismDetectionEngine.PlagiarismComputation unrelatedRes = engine.analyze(unrelated, corpus);
        assertThat(unrelatedRes.overallSimilarityPct().doubleValue()).isEqualTo(0.0);
        assertThat(unrelatedRes.similarityBand()).isEqualTo(SimilarityBand.NONE_DETECTED);
        assertThat(unrelatedRes.matches()).isEmpty();
    }
}
