# Research Gap & Proposed Positioning — VeriText Guard

**Document ID:** `RES-GAP-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 2 – Research & Existing Product Analysis  
**Status:** Draft for Review

> [!IMPORTANT]
> **Accuracy Non-Claim Statement:** VeriText Guard does **not** claim to be more accurate than commercial platforms such as Turnitin, Grammarly, Copyscape, GPTZero, Originality.ai, or Copyleaks. Quantitative performance of VeriText Guard has not yet been measured and will be evaluated empirically against public, synthetic, and explicitly consented datasets during the testing phase (`SC-02`, `SC-03`).

---

## 1. Identified Research & Product Gaps

Reviewing commercial plagiarism detectors, commercial AI-content detectors, and peer-reviewed academic evaluations (Foltýnek et al., 2020; Weber-Wulff et al., 2023; Liang et al., 2023; Sadasivan et al., 2023) reveals seven clear workflow, usability, and transparency gaps that justify building **VeriText Guard**:

### 1.1 Fragmented Plagiarism and AI-Detection Workflows
Many institutions and individual users rely on separate tools for textual similarity (e.g., Copyscape or a standalone similarity checker) and AI-writing evaluation (e.g., GPTZero). Even on platforms that offer both capabilities, features are often separated across product tiers, gated behind LMS add-ons (Turnitin Originality), or billed at multiplied credit rates (e.g., Originality.ai charging double credits when combining plagiarism and AI checks). Running two disjoint workflows wastes reviewer time and disconnects two tightly related academic integrity questions.

### 1.2 Difficulty Interpreting Multi-Tool Outputs
When users run a document through separate plagiarism and AI tools, they receive results using incompatible scoring scales, visual layouts, and terminology (e.g., a similarity percentage over web indices alongside a separate perplexity-based AI probability score). Without a unified structure, students and faculty struggle to synthesize what the combined evidence actually indicates.

### 1.3 Absence of a Single Combined Report
Faculty reviews and student pre-submission checks benefit from a single, portable artifact containing document provenance, similarity findings, matched reference passages, probabilistic AI indicators, and methodological disclaimers. Existing tools frequently require exporting separate reports or manually screenshotting dashboards across platforms.

### 1.4 Limited Role-Scoped Analysis History & Accessibility
Commercial tools often restrict access in ways that leave gaps for academic self-learning and lightweight review:
- **Turnitin** restricts access strictly to institutional LMS contracts with no direct student self-purchase option.
- **Paywalled consumer tools** (Grammarly Pro, Originality.ai, higher tiers of GPTZero/Copyleaks) lock downloadable reports, batch checks, or combined scans behind recurring fees or per-word credit limits.
- **Consumer-only tools** lack structured, role-scoped academic history distinguishing a student's private self-checks from a faculty member's authorized review history.

### 1.5 Need for a Simple, Dual-Upload Interface for Students and Faculty
Both **Students** (seeking formative self-checks before submission) and **Faculty / Reviewers** (evaluating submitted or reference texts) need a clean, straightforward web interface to upload documents, initiate analysis, and inspect results without requiring complex LMS administration or agency-oriented SEO dashboards.

### 1.6 Lack of Operational Transparency About Detection Boundaries
Commercial marketing frequently emphasizes large web-crawl counts or headline accuracy claims (such as ">99% accuracy"). Yet academic research highlights critical boundaries:
- Similarity tools only detect overlap against **indexed sources** and struggle with heavy paraphrasing or translation (Foltýnek et al., 2020).
- AI detectors exhibit vulnerability to light obfuscation/paraphrasing (Weber-Wulff et al., 2023; Sadasivan et al., 2023) and elevated false-positive rates on non-native English writing (Liang et al., 2023).

Users need explicit disclosures stating **exactly what corpus was searched** and **why AI detection is probabilistic rather than definitive**.

### 1.7 Risk of Treating Automated Scores as Definitive Proof
Weber-Wulff et al. (2023) and Foltýnek et al. (2020) both warn against treating automated similarity or AI-detection scores as conclusive proof of academic misconduct. Software tools must explicitly frame themselves as **decision-support aids requiring human review** for any consequential academic action.

---

## 2. Opportunity Summary

| Identified Gap | How VeriText Guard Addresses the Gap (Within Step 1 MVP Scope) |
| :--- | :--- |
| Separate plagiarism & AI workflows | Executes both **Plagiarism Analysis (`WF-05`)** and **AI-Generated Content Assessment (`WF-06`)** inside one 9-stage pipeline. |
| Multi-tool result confusion | Consolidates similarity findings, matched passages, and probabilistic AI indicators in one consistent UI view (`FR-RPT-01`). |
| Lack of a unified deliverable | Generates a single downloadable **Combined Report (`WF-08`)** containing both assessments and scope disclaimers. |
| Fragmented history & access barriers | Provides persistent **Analysis History (`WF-09`)** scoped by role: private own history for Students, authorized review history for Faculty. |
| Complex or restricted interfaces | Offers a unified **React (`JavaScript / TypeScript`)** interface where both **Students** and **Faculty / Reviewers** can upload documents directly (`FR-DOC-01`). |
| Opaque boundaries & overconfident claims | Discloses the exact **defined reference corpus** (never claiming whole-internet search) and presents AI detection strictly as **probabilistic**. |
| Unaudited/automated sanction risks | Embeds mandatory **human-review disclaimers** on all results/reports (`FR-ANL-06`) and provides **Administrator** monitoring and audit logs (`FR-ADM-01`–`06`). |

---

## 3. Proposed VeriText Guard Positioning

Aligned strictly with the approved Step 1 [PRD.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/PRD.md) and [MVP-scope.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/MVP-scope.md), **VeriText Guard** is positioned not as a replacement for global commercial publishing indexes, but as a **transparent, self-hosted, role-governed academic document verification web application** built for college capstone deployment and institutional evaluation.

### Core System Capabilities
- **Student & Faculty / Reviewer Accounts:** Both roles can register, log in, upload supported documents (`.txt`, text-based `.pdf`, `.docx`), initiate analysis, view combined results, and download Combined Reports.
- **Administrator Management:** Dedicated governance capabilities to manage user accounts/roles, monitor system activities, view audit logs, manage runtime configurations, monitor processing operations, and curate the defined reference corpus.
- **Document Upload & Validation (`WF-02`–`WF-03`):** Enforces format, MIME/signature, size, and filename safety checks before processing.
- **Text Extraction (`WF-04`):** Normalizes extractable plain text to UTF-8 and enforces minimum word-count rules.
- **Corpus-Bounded Plagiarism Similarity Analysis (`WF-05`):** Computes deterministic textual similarity strictly against the defined, administrator-managed reference corpus (comprising public, synthetic, and explicitly consented texts).
- **Probabilistic AI-Generated Content Assessment (`WF-06`):** Produces probabilistic AI-likelihood indicators and explanatory signals with explicit non-deterministic disclaimers.
- **Combined Analysis Report (`WF-08`):** Unifies plagiarism findings, AI-content assessment, corpus scope notice, and mandatory human-review warning into a single downloadable report.
- **Analysis History (`WF-09`):** Maintains private personal history for Students and authorized review history for Faculty / Reviewers.
- **Audit & Administrative Management:** Records security and operational audit events backed by PostgreSQL persistence.

### Approved Architectural Foundation
- **Frontend:** React (`JavaScript / TypeScript`)
- **Backend:** Java, Spring Boot, REST APIs
- **Database:** PostgreSQL
- **Testing:** Playwright, Jest
- **Containerization:** Docker
