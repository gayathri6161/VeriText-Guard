# Evaluation Dataset Design — VeriText Guard

**Document ID:** `DAT-EVL-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 3 – Data Collection & Data Dictionary  
**Aligned Criteria:** `SC-01`–`SC-07`, `DAT-SRC-001`, `DAT-INV-001`

> [!IMPORTANT]
> **Scope & Interpretation Guardrails:**
> 1. **AI-Content Labels Reflect Creation Process Only:** Ground-truth AI labels in `dataset-manifest.csv` document *how each synthetic sample was created*; they do **not** establish that an unknown real-world document was written by AI.
> 2. **Corpus-Bounded Plagiarism Scope:** Plagiarism metrics apply strictly against VeriText Guard's indexed reference corpus (`VTG-ORG-001`–`004` in the initial fixture set), never claiming open-internet coverage.
> 3. **No Premature Accuracy Proof:** This 24-document starter dataset verifies pipeline correctness, regression behavior, and baseline scoring behavior—it does **not** by itself prove real-world statistical detection accuracy.

---

## 1. Purpose & Evaluation Architecture

The sample dataset (`data/sample/`, `24` documents) supports functional, integration, and baseline evaluation tests across the 9-stage workflow (`WF-01`–`WF-09`) while keeping training/calibration strictly separated from held-out real-world evaluation.

### 1.1 Ground-Truth Label Taxonomy

#### Plagiarism Ground-Truth Categories (`expected_plagiarism_relationship`)
| Label | Meaning in Ground Truth | Fixture IDs | Expected Plagiarism Engine Behavior (When `VTG-ORG-*` Are Indexed) |
| :--- | :--- | :--- | :--- |
| `REFERENCE_ORIGINAL` | Indexed reference corpus source document | `VTG-ORG-001`–`004` | Acts as the target corpus against which submissions are compared (self-match excluded if testing against corpus, or `100%` if submitted as duplicate check). |
| `DIRECT_COPY_FULL` | Verbatim duplicate of a corpus source | `VTG-CPY-001` | High similarity score (expected near `95%–100%`), exact passage match to `VTG-ORG-001`. |
| `DIRECT_COPY_NEAR_VERBATIM` | Near-verbatim copy with minor transitions | `VTG-CPY-003` | High similarity score, strong match to `VTG-ORG-003`. |
| `PARTIAL_DIRECT_COPY` | Original framing + verbatim/patchwork copied segments or hybrid reuse | `VTG-CPY-002`, `VTG-CPY-004`, `VTG-MIX-002`, `VTG-MIX-004` | Moderate/partial similarity score proportional to copied span, accurately pinpointing matched source (`VTG-ORG-*`). |
| `PARAPHRASED` | Structural/lexical rewording of a corpus source | `VTG-PAR-001`–`004` | Tests lexical sensitivity limits (`LIM-02`); documents exact observed recall gap on paraphrased reuse. |
| `PARTIAL_PARAPHRASED` | Hybrid paraphrased reuse + newly authored AI section | `VTG-MIX-003` | Evaluates partial overlap attribution under paraphrasing + mixed authorship. |
| `NO_KNOWN_OVERLAP` | Independent topic text not derived from `VTG-ORG-*` | `VTG-HUM-001`–`004`, `VTG-AIG-001`–`004`, `VTG-MIX-001` | Low/near-zero corpus similarity (`TP=0` expected; monitors false-positive matches). |

#### AI-Content Creation-Process Categories (`expected_ai_content_category`)
| Label | Known Creation Process | Fixture IDs | Role in Evaluation |
| :--- | :--- | :--- | :--- |
| `HUMAN_STYLE_BASELINE` | Synthetically authored human-style academic/informational prose baseline | `VTG-HUM-001`–`004`, `VTG-ORG-001`–`004` | Baseline non-LLM-template test fixtures for pipeline checks; must be supplemented with real human-written public/consented texts in Phase 6 (`SC-03`). |
| `AI_GENERATED` | Synthetically generated via LLM style across varied topics | `VTG-AIG-001`–`004` | Positive AI-style test cases for `WF-06` and Combined Report output verification. |
| `MIXED_HUMAN_AND_AI` | Human-style framing combined with AI-styled paragraphs | `VTG-MIX-001`, `VTG-MIX-004` | Tests sensitivity and moderate/elevated likelihood band reporting on hybrid documents. |
| `MIXED_ORIGINAL_AND_AI` | Reused/paraphrased corpus passage combined with AI-styled expansion | `VTG-MIX-002`, `VTG-MIX-003` | Tests simultaneous triggering of both `WF-05` (plagiarism) and `WF-06` (AI assessment) in one Combined Report (`WF-08`). |
| `DERIVED_FROM_ORIGINAL` / `SYNTHETIC_PARAPHRASE` | Copied or paraphrased plagiarism fixtures derived from `VTG-ORG-*` | `VTG-CPY-001`–`004`, `VTG-PAR-001`–`004` | Tests plagiarism path primarily; tracks whether paraphrasing alters AI-likelihood signals. |

---

## 2. Test-Case Suite Mapping (`TC-DATA-*`)

| Test Case ID | Test Focus | Input Sample IDs | Corpus State | Linked Success Criterion |
| :--- | :--- | :--- | :--- | :--- |
| `TC-DATA-01` | **No-Overlap Original Baseline** | `VTG-HUM-001`–`004` | `VTG-ORG-001`–`004` enabled | `SC-01`, `SC-02` (FPR check) |
| `TC-DATA-02` | **Full & Near-Duplicate Detection** | `VTG-CPY-001`, `VTG-CPY-003` | `VTG-ORG-001`–`004` enabled | `SC-02` (Recall / Precision) |
| `TC-DATA-03` | **Partial & Patchwork Overlap** | `VTG-CPY-002`, `VTG-CPY-004` | `VTG-ORG-001`–`004` enabled | `SC-02` (Offset & source attribution) |
| `TC-DATA-04` | **Paraphrase Sensitivity Benchmark** | `VTG-PAR-001`–`004` | `VTG-ORG-001`–`004` enabled | `SC-02` (Paraphrase recall measurement) |
| `TC-DATA-05` | **AI-Generated Text Assessment** | `VTG-AIG-001`–`004` | `VTG-ORG-001`–`004` enabled | `SC-01`, `SC-03` |
| `TC-DATA-06` | **Mixed-Content Dual-Trigger Cases** | `VTG-MIX-001`–`004` | `VTG-ORG-001`–`004` enabled | `SC-01`, `SC-02`, `SC-03` (`WF-08` Combined Report) |
| `TC-DATA-07` | **Negative Validation & Edge Inputs** | Synthetic invalid files generated at test runtime (`0`-byte, `>10 MB`, `<50 words`, disguised `.exe`, image-only PDF) | N/A | `SC-01`, `SC-06`, `SC-07` |

---

## 3. Training vs. Evaluation Separation

1. **Zero Overfitting to Sample Fixtures:** Because VeriText Guard's plagiarism engine (`WF-05`) uses deterministic lexical matching (n-gram/TF-IDF) and its MVP AI-content scoring (`WF-06`) uses interpretable statistical/stylometric features (`ASM-09`), any threshold tuning or weight calibration performed in Step 4 **must not** be tuned exclusively on `data/sample/` and then reported as unbiased accuracy.
2. **Held-Out External Evaluation in Phase 6 (`SC-02`, `SC-03`):**
   - `data/sample/` serves as a **deterministic functional, regression, and demonstration suite** (`TC-DATA-01`–`06`).
   - Quantitative precision/recall/F1/ROC-AUC/FPR reporting in Phase 6 (`SC-02`, `SC-03`) shall incorporate **held-out samples** from approved external open datasets documented in [data-sources.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/data/data-sources.md) (such as attributed slices of **RAID** `[MIT]`, **M4GT-Bench** `[CC BY 4.0]`, and **PAN-PC-11** `[CC-BY 4.0]`, plus explicitly consented human academic writing if available).

---

## 4. Known Limitations & Bias Considerations

1. **Synthetic Baseline Limitation:** Because `VTG-HUM-001`–`004` are synthetically authored baseline texts rather than real student essays, they cannot validate real-world human stylistic diversity or ESL writing patterns.
2. **Length Uniformity (`99–152` words):** Short single-topic samples (`~100–150` words) have higher statistical variance for burstiness/perplexity heuristics than full-length 1,500–5,000 word term papers; Phase 6 latency and accuracy tests (`SC-03`, `SC-04`) must include longer documents as well.
3. **Non-Native English Bias Risk:** Per Liang et al. (2023), statistical AI detectors can exhibit elevated false positives on non-native English writing. External evaluation sets in Phase 6 should explicitly track False Positive Rate (FPR) across diverse writing styles and reinforce mandatory human review (`FR-ANL-06`).
4. **File Format Coverage in Starter Fixtures:** The 24 checked-in sample files are UTF-8 `.txt` to keep repository diffs clean and human-auditable; `.pdf` and `.docx` parsing paths will be tested using generated test artifacts during Step 4/5 automated tests (`TC-DATA-07`).
