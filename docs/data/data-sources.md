# Data Source Selection & Permissions — VeriText Guard

**Document ID:** `DAT-SRC-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 3 – Data Collection & Data Dictionary  
**Access / Verification Date:** `2026-12-16`

> [!IMPORTANT]
> **Provenance & Licensing Policy:** Publicly accessible datasets are **not** assumed free to reuse or redistribute commercially. Every external benchmark investigated below was checked for license terms, access gates, and redistribution limits. Unconsented student assignments and copyrighted web scrapes are strictly excluded from VeriText Guard.

---

## 1. Candidate Data Sources Evaluated

### 1.1 PAN Plagiarism Corpus 2011 (PAN-PC-11)
- **Dataset Name:** PAN Plagiarism Corpus 2011 (`PAN-PC-11`)
- **Publisher / Authors:** Webis Group (Martin Potthast, Benno Stein, Andreas Eiselt, Alberto Barrón-Cedeño, Paolo Rosso)
- **Official Source URL:** https://doi.org/10.5281/zenodo.3250095
- **Description:** A widely cited academic evaluation corpus containing tens of thousands of source and suspicious documents with artificial and simulated plagiarism cases (verbatim, obfuscated, and cross-lingual cases) annotated with character-level offsets.
- **Data Format:** Plain-text (`.txt`) source and suspicious document files paired with XML ground-truth annotation files (`this_offset`, `this_length`, `source_offset`, `source_length`) conforming to the PAN XSD schema. Distributed as split compressed archives (`~1.7 GB` compressed; `~4.95 GB` uncompressed).
- **License / Usage Permission:** **Creative Commons Attribution 4.0 International (CC-BY 4.0)** on Zenodo, permitting sharing and adaptation with attribution (subject to Zenodo general non-military, legal terms; underlying source texts were assembled from public-domain literary/open sources by the organizers).
- **Access Requirements:** Open-access on Zenodo; no formal approval letter required (unlike earlier `Webis-PC-08`), downloadable directly or via standard Zenodo account.
- **Limitations:** Multi-gigabyte archive size is disproportionately heavy for a lightweight capstone repository; strict XML byte/character-offset parsing requires careful UTF-8/newline normalization; historical literary prose style differs from modern undergraduate essays.
- **MVP Suitability:** **Not bundled into MVP repository** (too large for initial demo). **Suitable as an optional Phase 6 external plagiarism benchmark** using a small, attributed subset if deeper evaluation is desired.

---

### 1.2 PAN 2025 Generative Plagiarism Detection Corpus
- **Dataset Name:** PAN 2025 Generative Plagiarism Detection (CLEF 2025 Task)
- **Publisher / Authors:** Webis Group (PAN / CLEF 2025 Organizers)
- **Official Source URLs:**
  - Task Documentation: https://pan.webis.de/clef25/pan25-web/generated-plagiarism-detection.html
  - Zenodo Record: https://doi.org/10.5281/zenodo.14969012
- **Description:** Benchmark dataset targeting LLM-paraphrased and generative plagiarism alignments derived from scientific articles.
- **Data Format:** Text and alignment annotations designed for PAN / TIRA evaluation pipelines.
- **License / Usage Permission:** **Restricted, research-only license.** Direct downloads are restricted because the corpus incorporates copyrighted scientific article text alongside LLM-paraphrased alignments. Commercial use and unapproved redistribution are **prohibited**.
- **Access Requirements:** Requires registration on the TIRA/PAN portal and submitting an academic/research data access request on Zenodo stating research intent.
- **Limitations:** Cannot be redistributed inside a public GitHub capstone repository; access approval dependency creates friction for reproducible self-contained grading/demos.
- **MVP Suitability:** **Not suitable for MVP bundling or redistribution.** May only be explored privately by an authorized researcher if formal Zenodo approval is obtained for offline evaluation.

---

### 1.3 RAID (Robust Evaluation of Machine-Generated Text Detectors)
- **Dataset Name:** RAID (*A Shared Benchmark for Robust Evaluation of Machine-Generated Text Detectors*)
- **Publisher / Authors:** Liam Dugan et al. (ACL 2024)
- **Official Source URLs:**
  - GitHub: https://github.com/liamdugan/raid
  - Hugging Face: https://huggingface.co/datasets/liamdugan/raid
- **Description:** Large-scale machine-generated text benchmark spanning over 10 million generations across multiple LLMs (`chatgpt`, `gpt4`, `llama-chat`, `mistral`, `cohere`, etc.), multiple domains (abstracts, books, code, news, poetry, recipes, reddit, reviews, wiki), decoding strategies, and adversarial attacks (`paraphrase`, `homoglyph`, `synonym`, `whitespace`, `zero_width_space`).
- **Data Format:** Tabular CSV / Hugging Face Arrow dataset (`id`, `source_id`, `adv_source_id`, `model`, `decoding`, `attack`, `domain`, `title`, `prompt`, `generation`). Total storage footprint across splits is approximately `16.7 GB`.
- **License / Usage Permission:** **MIT License** on the benchmark repository and Hugging Face distribution. *(Note: Users should still inspect individual domain origins—such as news or books—before redistributing raw extracts independently.)*
- **Access Requirements:** Publicly accessible via GitHub and Hugging Face (`streaming=True` supported for partial reads).
- **Limitations:** Full dataset (`~16.7 GB`) is far too large to commit to GitHub or bundle in the MVP Docker image; primarily focused on AI-detection rather than paired plagiarism source-document alignment.
- **MVP Suitability:** **Not bundled in full for MVP.** **Suitable as an optional Phase 6 external AI-detection benchmark** by streaming a small, documented, MIT-attributed test slice.

---

### 1.4 M4GT-Bench
- **Dataset Name:** M4GT-Bench (*Evaluation Benchmark for Black-Box Machine-Generated Text Detection*)
- **Publisher / Authors:** Yuxia Wang et al. (MBZUAI / ACL 2024)
- **Official Source URLs:**
  - Paper (arXiv): https://arxiv.org/abs/2402.11175
  - GitHub: https://github.com/mbzuai-nlp/M4GT-Bench
- **Description:** Multi-domain, multilingual benchmark covering binary human-vs-machine detection, multi-way model attribution, and **mixed human-machine text boundary detection** across academic and general domains.
- **Data Format:** Standard NLP JSON / CSV / text corpus splits organized by evaluation task.
- **License / Usage Permission:** Released under **Creative Commons Attribution 4.0 International (CC BY 4.0)** guidelines for research, teaching, and academic use with proper attribution; not verified for unrestricted commercial productization without checking upstream sub-corpus terms.
- **Access Requirements:** Publicly accessible via GitHub / academic distribution channels.
- **Limitations:** Primarily targets AI-generation and mixed-boundary detection rather than full-document plagiarism corpus matching; external download sizes exceed lightweight capstone starter fixture needs.
- **MVP Suitability:** **Suitable for optional Phase 6 external benchmarking** (especially for mixed-content boundary reference), **not bundled directly into the initial MVP sample folder**.

---

### 1.5 VeriText Guard Synthetic Sample Dataset *(Selected Primary MVP Dataset)*
- **Dataset Name:** VeriText Guard Synthetic Capstone Sample Dataset (`data/sample/`)
- **Publisher / Authors:** VeriText Guard Capstone Project (`2026-12-16`)
- **Official Source URL:** Internal repository path (`data/sample/` + `data/sample/dataset-manifest.csv`)
- **Description:** A curated, reproducible 24-document synthetic dataset spanning human-style baselines, AI-generated texts, reference corpus originals, direct copies (full and partial), paraphrased documents, and mixed-content hybrids.
- **Data Format:** UTF-8 plain text (`.txt`) files paired with a structured CSV manifest (`dataset-manifest.csv`).
- **License / Usage Permission:** Created specifically as synthetic capstone test assets (`Permitted Internal/Educational Use`); zero copyrighted third-party text, zero PII, and zero private student assignments.
- **Access Requirements:** Directly versioned inside the project repository (`data/sample/`).
- **Limitations:** Synthetic baseline documents simulate human academic/informational prose for functional and pipeline verification; they do **not** represent real-world human student submissions and cannot alone prove real-world AI-detection accuracy.
- **MVP Suitability:** **Selected as Primary MVP & Demonstration Dataset.**

---

## 2. Summary Decision Matrix

| Source | Primary Focus | License / Terms | Redistribution / GitHub Bundling | MVP Decision |
| :--- | :--- | :--- | :--- | :--- |
| **PAN-PC-11** | Plagiarism alignment | CC-BY 4.0 (Zenodo) | Too large (`~1.7–4.95 GB`) to bundle | External Phase 6 benchmark candidate |
| **PAN 2025 Generative Plagiarism** | Generative/LLM plagiarism | **Restricted, research-only** | **Prohibited** without approval | Excluded from MVP repo |
| **RAID** | AI-generated text + attacks | MIT License | Too large (`~16.7 GB`) to bundle | External Phase 6 sampled benchmark |
| **M4GT-Bench** | AI detection + mixed boundary | CC BY 4.0 (research/teaching) | Not bundled in MVP fixtures | External Phase 6 benchmark candidate |
| **VeriText Guard Synthetic Dataset** | Dual plagiarism + AI workflow | Synthetic Capstone Test Asset | **Approved & versioned** (`data/sample/`) | **Primary MVP dataset** |
