# Combined Report Design — VeriText Guard

**Document ID:** `DES-RPT-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Aligned Requirements:** `FR-ANL-02`–`06`, `FR-RPT-01`–`02`, `NFR-PRIV-04`, `ASM-06`

---

## 1. Purpose & Design Philosophy

Commercial tools frequently split textual similarity and AI writing detection into disconnected reports or separate products (Step 2 Research Gap). VeriText Guard unifies both outputs into **one Combined Report** (`WF-08`) that presents quantitative findings alongside transparent scope disclosures and mandatory human-review warnings.

---

## 2. Combined Report Structure

Every Combined Report (`CombinedReport` entity) contains eight mandatory sections:

| Section | Included Fields & Content | Purpose |
| :--- | :--- | :--- |
| **1. Report Header & Provenance** | `reportId`, `jobId`, `analysisTimestamp` (UTC), `processingStatus` (`COMPLETED`), `durationMs`, engine versions (`algorithmVersion`, `modelVersion`) | Full auditability and reproducibility. |
| **2. Mandatory Human-Review Banner** | Prominent warning stating automated results are **decision-support signals only** and that consequential academic decisions **require human review**. | Prevents automated penalties (`CON-04`, `FR-ANL-06`). |
| **3. Document Information** | `documentId`, `documentTitle`, `courseOrContextTag`, `originalFilename`, `declaredExtension`, `wordCount`, `characterCount`, `sha256Checksum` (truncated/full digest), `uploadedAt` | Unambiguously ties report to exact submitted file bytes. |
| **4. Plagiarism Similarity Assessment (`WF-05`)** | `overallSimilarityPct` (`0.00%–100.00%`), `similarityBand`, `corpusDocCount`, and explicit **Corpus Scope Notice** stating comparison is strictly bounded to VeriText Guard's defined reference corpus. | Prevents false assumption of internet-wide checking (`CON-02`). |
| **5. Matched Source Information** | List of `PlagiarismMatch` records (`externalDocCode`, `sourceTitle`, `matchSimilarityPct`, `submittedStartOffset`–`EndOffset`, `matchedExcerpt`). Shows `"No matching passages detected within the indexed reference corpus"` when `0` matches occur. | Gives reviewers verifiable text evidence. |
| **6. AI-Generated Content Assessment (`WF-06`)** | `aiLikelihoodScore` (`0.00%–100.00%`), `likelihoodBand` (`LOW_LIKELIHOOD`, `MODERATE_LIKELIHOOD`, `ELEVATED_LIKELIHOOD`), and interpretable `signalBreakdown` (e.g., sentence-length variance, lexical diversity, n-gram repetition). | Replaces opaque "black-box" numbers with transparent signals. |
| **7. Score Limitation & Fairness Explanations** | Explicit statement that **AI detection is probabilistic, is NOT 100% accurate, and does NOT prove authorship**, noting higher false-positive risks on short, formulaic, or non-native English writing (Liang et al., 2023; Weber-Wulff et al., 2023), plus lexical paraphrase limits (`LIM-02`). | Educates Student and Faculty readers against over-reliance. |
| **8. Downloadable Report Concept** | Exportable standalone artifact (`GET /api/v1/reports/{reportId}/download`) preserving all sections above cleanly for offline academic review or archiving. | Supports portable sharing & archival (`FR-RPT-02`). |

---

## 3. Conceptual Layout Mockup (On-Screen & Downloaded Artifact)

```text
========================================================================
VERITEXT GUARD — COMBINED DOCUMENT ANALYSIS REPORT
Report ID: r1e2p3o4-...          Analyzed At: 2026-12-16T10:15:07Z
Job Status: COMPLETED (3,120 ms)
========================================================================

[!] MANDATORY HUMAN REVIEW NOTICE
VeriText Guard outputs are decision-support aids only. They do NOT
constitute definitive proof of plagiarism or AI authorship. Human review
is required before any consequential academic or disciplinary decision.

------------------------------------------------------------------------
1. DOCUMENT INFORMATION
------------------------------------------------------------------------
Title:           Supply Chain Resilience Draft
Context Tag:     CS-490-CAPSTONE
File Name:       supply_chain_draft.txt (117 words, 790 chars)
SHA-256 Digest:  9f86d081884c7d65...

------------------------------------------------------------------------
2. PLAGIARISM SIMILARITY ASSESSMENT (Corpus-Bounded)
------------------------------------------------------------------------
Overall Similarity:  38.20%  [ MODERATE SIMILARITY ]
Reference Corpus:    24 enabled corpus documents (ngram-tfidf-v1.0)
Corpus Scope Note:   Similarity reflects matches strictly within
                     VeriText Guard's administrator-managed reference
                     corpus. It does NOT cover the entire internet.

Matched Sources:
  [1] VTG-ORG-001 — "Supply Chain Resilience Strategies" (38.20%)
      Offsets: chars 140..412
      Excerpt: "Building supply chain resilience does not require
      abandoning cost discipline altogether; rather, it involves..."

------------------------------------------------------------------------
3. AI-GENERATED CONTENT ASSESSMENT (Probabilistic)
------------------------------------------------------------------------
Probabilistic AI Likelihood:  64.50%  [ MODERATE LIKELIHOOD ]
Model Version:                stylometric-v1.0
Observable Signals:
  - Sentence Length Variance: 4.20
  - Lexical Diversity:        0.58
  - N-gram Repetition Index:  0.21

Limitation Notice:   AI-content detection is probabilistic and is NOT
                     100% accurate. Short texts, technical prose, and
                     non-native English writing may trigger false
                     positives; paraphrasing may cause false negatives.
========================================================================
```

---

## 4. Downloadable Report Format (`ASM-06` Finalized)

- **Confirmed Primary Download Format:** **PDF** generated on the Spring Boot backend (`GET /api/v1/reports/{reportId}/download`), embedding all disclaimers, timestamps, SHA-256 digest, matched corpus excerpts, and probabilistic AI signals into a portable academic document.
- **Structured Internal Representation:** Internal report data remains structured in PostgreSQL (`CombinedReport`, `PlagiarismResult`, `PlagiarismMatch`, `AiAssessmentResult`) and REST JSON (`GET /api/v1/reports/{reportId}`) so the React TypeScript UI and future integrations can consume structured fields cleanly without re-parsing PDFs.
