# Sample Dataset Inventory — VeriText Guard

**Document ID:** `DAT-INV-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 3 – Data Collection & Data Dictionary  
**Manifest File:** [dataset-manifest.csv](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/data/sample/dataset-manifest.csv)  
**Creation Date:** `2026-12-16`

> [!WARNING]
> **Synthetic Provenance Notice:** All 24 sample files in `data/sample/` are **synthetic test fixtures** authored specifically for VeriText Guard MVP testing and demonstration. **None of these files are real student submissions**, and none contain real personal information (PII).

---

## 1. Dataset Overview & Distribution

The initial reproducible sample dataset comprises **24 UTF-8 `.txt` documents** organized into **6 folders** (4 documents per category), ranging from `99` to `152` words per document (all exceeding the `50`-word minimum extractable text threshold in `FR-DOC-04`):

| Folder / Category | Count | ID Prefix | Primary Role in Testing |
| :--- | :---: | :--- | :--- |
| `data/sample/human-written/` | 4 | `VTG-HUM-001`–`004` | Original no-overlap prose baselines (academic & informational styles) |
| `data/sample/ai-generated/` | 4 | `VTG-AIG-001`–`004` | Synthetic AI-generated prose across 4 topics & styles (no corpus overlap) |
| `data/sample/plagiarism-originals/` | 4 | `VTG-ORG-001`–`004` | Reference corpus originals indexed for plagiarism matching |
| `data/sample/plagiarism-copied/` | 4 | `VTG-CPY-001`–`004` | Full verbatim, near-verbatim, partial, and mosaic copies of `VTG-ORG-*` |
| `data/sample/plagiarism-paraphrased/` | 4 | `VTG-PAR-001`–`004` | Structural, lexical, and condensed paraphrases of `VTG-ORG-*` |
| `data/sample/mixed-content/` | 4 | `VTG-MIX-001`–`004` | Mixed authorship (`human-style + AI`) and mixed reuse + AI hybrids |
| **Total** | **24** | — | **Complete end-to-end MVP test coverage** |

---

## 2. Naming & ID Conventions

- **Document ID Format:** `VTG-<CAT>-<NNN>` where `<CAT>` ∈ `{HUM, AIG, ORG, CPY, PAR, MIX}` and `<NNN>` is a zero-padded 3-digit sequence (`001`–`004`).
- **File Name Format:** `vtg-<cat>-<nnn>-<short-kebab-topic>.txt` (lowercase, ASCII, hyphen-separated, matching safe filename validation rules).

---

## 3. Complete Sample Dataset Inventory

| Document ID | File Name | Category | Topic | Author / Source Type | Generation Method | Original Source ID | Expected Plagiarism Relationship | Expected AI Category | Format | Words | Date | License / Permission |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| `VTG-HUM-001` | `vtg-hum-001-urban-heat-islands.txt` | `human-written` | Urban Microclimates & Heat Islands | Synthetic (Human-Style Academic Baseline) | Synthetically authored original academic-style paragraphs; not a real student submission | — | `NO_KNOWN_OVERLAP` | `HUMAN_STYLE_BASELINE` | `txt` | 152 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-HUM-002` | `vtg-hum-002-open-source-governance.txt` | `human-written` | Open-Source Software Governance | Synthetic (Human-Style Academic Baseline) | Synthetically authored original academic-style paragraphs; not a real student submission | — | `NO_KNOWN_OVERLAP` | `HUMAN_STYLE_BASELINE` | `txt` | 136 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-HUM-003` | `vtg-hum-003-rainwater-harvesting.txt` | `human-written` | Campus Rainwater Harvesting Systems | Synthetic (Human-Style Informational Baseline) | Synthetically authored original informational paragraphs; not a real student submission | — | `NO_KNOWN_OVERLAP` | `HUMAN_STYLE_BASELINE` | `txt` | 123 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-HUM-004` | `vtg-hum-004-database-indexing-notes.txt` | `human-written` | Relational Database Indexing Basics | Synthetic (Human-Style Informational Baseline) | Synthetically authored original technical-note paragraphs; not a real student submission | — | `NO_KNOWN_OVERLAP` | `HUMAN_STYLE_BASELINE` | `txt` | 140 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-AIG-001` | `vtg-aig-001-quantum-cryptography-overview.txt` | `ai-generated` | Post-Quantum Cryptography Overview | Synthetic (AI-Generated) | LLM synthesis in formal academic survey style | — | `NO_KNOWN_OVERLAP` | `AI_GENERATED` | `txt` | 133 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-AIG-002` | `vtg-aig-002-remote-work-productivity.txt` | `ai-generated` | Remote Work & Team Collaboration | Synthetic (AI-Generated) | LLM synthesis in analytical essay style | — | `NO_KNOWN_OVERLAP` | `AI_GENERATED` | `txt` | 133 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-AIG-003` | `vtg-aig-003-precision-agriculture-iot.txt` | `ai-generated` | IoT Sensors in Precision Agriculture | Synthetic (AI-Generated) | LLM synthesis in technical explainer style | — | `NO_KNOWN_OVERLAP` | `AI_GENERATED` | `txt` | 122 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-AIG-004` | `vtg-aig-004-sleep-memory-consolidation.txt` | `ai-generated` | Sleep Architecture & Memory Consolidation | Synthetic (AI-Generated) | LLM synthesis in academic summary style | — | `NO_KNOWN_OVERLAP` | `AI_GENERATED` | `txt` | 125 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-ORG-001` | `vtg-org-001-supply-chain-resilience.txt` | `plagiarism-originals` | Supply Chain Resilience Strategies | Synthetic (Reference Corpus Original) | Synthetically authored reference corpus document | — | `REFERENCE_ORIGINAL` | `HUMAN_STYLE_BASELINE` | `txt` | 112 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-ORG-002` | `vtg-org-002-distributed-consensus-raft.txt` | `plagiarism-originals` | Distributed Consensus & Fault Tolerance | Synthetic (Reference Corpus Original) | Synthetically authored reference corpus document | — | `REFERENCE_ORIGINAL` | `HUMAN_STYLE_BASELINE` | `txt` | 115 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-ORG-003` | `vtg-org-003-microplastics-freshwater.txt` | `plagiarism-originals` | Microplastics in Freshwater Ecosystems | Synthetic (Reference Corpus Original) | Synthetically authored reference corpus document | — | `REFERENCE_ORIGINAL` | `HUMAN_STYLE_BASELINE` | `txt` | 115 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-ORG-004` | `vtg-org-004-accessible-web-design.txt` | `plagiarism-originals` | Inclusive & Accessible Web Design | Synthetic (Reference Corpus Original) | Synthetically authored reference corpus document | — | `REFERENCE_ORIGINAL` | `HUMAN_STYLE_BASELINE` | `txt` | 112 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-CPY-001` | `vtg-cpy-001-supply-chain-direct-copy.txt` | `plagiarism-copied` | Supply Chain Resilience Strategies | Synthetic (Derived Plagiarism Fixture) | Full verbatim duplicate of `VTG-ORG-001` | `VTG-ORG-001` | `DIRECT_COPY_FULL` | `DERIVED_FROM_ORIGINAL` | `txt` | 112 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-CPY-002` | `vtg-cpy-002-consensus-partial-copy.txt` | `plagiarism-copied` | Distributed Consensus & Fault Tolerance | Synthetic (Derived Plagiarism Fixture) | Original intro/conclusion wrapping verbatim paragraph from `VTG-ORG-002` | `VTG-ORG-002` | `PARTIAL_DIRECT_COPY` | `DERIVED_FROM_ORIGINAL` | `txt` | 130 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-CPY-003` | `vtg-cpy-003-microplastics-direct-copy.txt` | `plagiarism-copied` | Microplastics in Freshwater Ecosystems | Synthetic (Derived Plagiarism Fixture) | Near-verbatim copy of `VTG-ORG-003` with minor opening transitions | `VTG-ORG-003` | `DIRECT_COPY_NEAR_VERBATIM` | `DERIVED_FROM_ORIGINAL` | `txt` | 120 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-CPY-004` | `vtg-cpy-004-accessibility-patchwork-copy.txt` | `plagiarism-copied` | Inclusive & Accessible Web Design | Synthetic (Derived Plagiarism Fixture) | Mosaic patchwork of original sentences and verbatim sentences from `VTG-ORG-004` | `VTG-ORG-004` | `PARTIAL_DIRECT_COPY` | `DERIVED_FROM_ORIGINAL` | `txt` | 109 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-PAR-001` | `vtg-par-001-supply-chain-paraphrase.txt` | `plagiarism-paraphrased` | Supply Chain Resilience Strategies | Synthetic (Derived Paraphrase Fixture) | Structural and lexical paraphrase of `VTG-ORG-001` | `VTG-ORG-001` | `PARAPHRASED` | `SYNTHETIC_PARAPHRASE` | `txt` | 123 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-PAR-002` | `vtg-par-002-consensus-paraphrase.txt` | `plagiarism-paraphrased` | Distributed Consensus & Fault Tolerance | Synthetic (Derived Paraphrase Fixture) | Synonym substitution and clause reordering from `VTG-ORG-002` | `VTG-ORG-002` | `PARAPHRASED` | `SYNTHETIC_PARAPHRASE` | `txt` | 116 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-PAR-003` | `vtg-par-003-microplastics-paraphrase.txt` | `plagiarism-paraphrased` | Microplastics in Freshwater Ecosystems | Synthetic (Derived Paraphrase Fixture) | Condensed and reworded paraphrase of `VTG-ORG-003` | `VTG-ORG-003` | `PARAPHRASED` | `SYNTHETIC_PARAPHRASE` | `txt` | 116 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-PAR-004` | `vtg-par-004-accessibility-paraphrase.txt` | `plagiarism-paraphrased` | Inclusive & Accessible Web Design | Synthetic (Derived Paraphrase Fixture) | Reworded paraphrase of `VTG-ORG-004` with altered structure | `VTG-ORG-004` | `PARAPHRASED` | `SYNTHETIC_PARAPHRASE` | `txt` | 102 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-MIX-001` | `vtg-mix-001-ai-ethics-mixed-authorship.txt` | `mixed-content` | AI Ethics & Academic Governance | Synthetic (Hybrid Authorship Fixture) | Human-style baseline intro/conclusion + LLM-styled body | — | `NO_KNOWN_OVERLAP` | `MIXED_HUMAN_AND_AI` | `txt` | 128 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-MIX-002` | `vtg-mix-002-supply-chain-mixed-reuse-ai.txt` | `mixed-content` | Supply Chain Resilience & Predictive Analytics | Synthetic (Hybrid Reuse + AI Fixture) | Verbatim excerpt from `VTG-ORG-001` + AI-styled analytical section | `VTG-ORG-001` | `PARTIAL_DIRECT_COPY` | `MIXED_ORIGINAL_AND_AI` | `txt` | 117 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-MIX-003` | `vtg-mix-003-freshwater-mixed-paraphrase-ai.txt` | `mixed-content` | Freshwater Microplastics & Remediation Policy | Synthetic (Hybrid Paraphrase + AI Fixture) | Paraphrased opening from `VTG-ORG-003` + AI-styled policy section | `VTG-ORG-003` | `PARTIAL_PARAPHRASED` | `MIXED_ORIGINAL_AND_AI` | `txt` | 99 | 2026-12-16 | Synthetic Capstone Test Asset |
| `VTG-MIX-004` | `vtg-mix-004-consensus-mixed-hybrid.txt` | `mixed-content` | Distributed Consensus & Cloud Architecture | Synthetic (Hybrid Authorship + Reuse Fixture) | Human-style framing + verbatim sentences from `VTG-ORG-002` + AI-styled summary | `VTG-ORG-002` | `PARTIAL_DIRECT_COPY` | `MIXED_HUMAN_AND_AI` | `txt` | 121 | 2026-12-16 | Synthetic Capstone Test Asset |
