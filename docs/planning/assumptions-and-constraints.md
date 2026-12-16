# Assumptions, Constraints & Project Limitations — VeriText Guard

**Document ID:** `PLN-AC-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

---

## 1. Purpose

This document records the confirmed technical, operational, and ethical **constraints**, inherent **project limitations**, and working **assumptions** (including open items requiring stakeholder validation prior to Step 2 implementation).

---

## 2. Project Constraints (`CON`)

| ID | Category | Constraint Description | Impact on Design |
| :--- | :--- | :--- | :--- |
| `CON-01` | Technology Stack | Approved blueprint stack: **Frontend:** React (`JavaScript / TypeScript`); **Backend:** Java, Spring Boot, REST APIs; **Database:** PostgreSQL; **Testing:** Playwright, Jest; **Containerization:** Docker. Additional frameworks or technologies shall not be introduced without explicit justification. | Frontend is built as a React SPA consuming JSON/file REST endpoints from Spring Boot, persisted in PostgreSQL, verified with Jest and Playwright, and packaged via Docker. |
| `CON-02` | Bounded Plagiarism Scope | Plagiarism detection must NOT claim to search the entire internet; it must operate strictly against a defined, administrator-managed reference corpus. | UI, REST API responses, and Combined Reports must explicitly name/scope the comparison corpus. |
| `CON-03` | Probabilistic AI Disclaimer | AI-generated content detection must NOT be described as 100% accurate; it must be presented as probabilistic. | Outputs must display likelihood scores/bands, contributing indicators, and uncertainty disclaimers. |
| `CON-04` | Mandatory Human Review | Automated scores must never trigger automatic grading penalties or disciplinary actions; human review is mandatory for consequential academic decisions. | No auto-sanction features; reports include explicit human-review requirements. |
| `CON-05` | Dataset Provenance | Evaluation datasets and reference corpus entries must use strictly **public, synthetic, or explicitly consented** texts. | Prohibits scraping copyrighted web sources or using unconsented student papers as test/corpus data. |
| `CON-06` | Honest Reporting | No fabricated research findings, test results, or success percentages may be documented prior to empirical testing. | Step 1 defines only target thresholds and measurement protocols (`SC-01`–`SC-07`). |
| `CON-07` | Dual-Role Upload | Both **Student** and **Faculty / Reviewer** roles must be able to upload documents and initiate analyses. | Upload and analysis REST endpoints and React routes must accept both `ROLE_STUDENT` and `ROLE_FACULTY`. |
| `CON-08` | Step 1 Boundary | Step 1 is strictly documentation and planning; no source code, DB schemas, Dockerfiles, or dependencies may be created yet. | Implementation begins only after explicit approval of Step 1. |

---

## 3. Project Limitations (`LIM`)

1. **`LIM-01` Bounded Corpus Coverage:** Because VeriText Guard compares against a curated local/PostgreSQL reference corpus rather than the live web or commercial publisher databases, similarity scores reflect overlap *only within the indexed corpus* (`0%` similarity does not guarantee global originality).
2. **`LIM-02` Heavy Paraphrasing Sensitivity:** Lexical/statistical similarity methods (n-gram shingling, TF-IDF cosine similarity) reliably detect verbatim and lightly edited text but have lower sensitivity to deep conceptual paraphrasing or cross-language translation.
3. **`LIM-03` Probabilistic AI Detection Uncertainty:** Modern generative models evolve rapidly, and short texts, formulaic academic prose (e.g., standard methods sections), or ESL (English as a Second Language) writing can trigger false positives or false negatives in probabilistic detectors.
4. **`LIM-04` No OCR in MVP:** Scanned PDFs or image-embedded text without an underlying text layer cannot be extracted in the MVP and will be rejected with a clear user message.
5. **`LIM-05` English-Language Primary Focus:** Text normalization, tokenization, and linguistic AI-assessment features in the MVP are calibrated for English academic documents; non-English texts may produce degraded or uncalibrated scores.
6. **`LIM-06` Capstone Scale Capacity:** Designed for local/academic Dockerized deployment and capstone-scale concurrency rather than multi-tenant cloud-scale streaming workloads.

---

## 4. Working Assumptions (`ASM`)

### 4.1 Confirmed Baseline Assumptions
- **`ASM-01` Runtime & Container Environment:** Development, testing, and demo environments will support **Docker** (to run the React frontend, Spring Boot REST backend, and PostgreSQL containers), alongside Java LTS and Node.js tooling strictly required to build/run React, Jest, and Playwright.
- **`ASM-02` Single-Institution / Capstone Scope:** A single PostgreSQL database serves all three roles within one logical academic instance (no multi-university tenant isolation required in MVP).
- **`ASM-03` Document Length Minimum:** Meaningful plagiarism and AI-content assessment requires a minimum extractable text length (assumed default: `≥ 50 words`, configurable by Administrator) to avoid unstable statistics on one-line inputs.

### 4.2 Assumptions Requiring Stakeholder Validation Before Step 2

The following design choices are assumed as sensible defaults in Step 1 and **should be confirmed prior to Step 2 implementation**:

| ID | Assumption / Open Question | Proposed Default for MVP | Why Validation Is Needed |
| :--- | :--- | :--- | :--- |
| `ASM-04` | **Faculty Registration & Verification Workflow:** How should a user obtain `ROLE_FACULTY` during registration (`FR-AUTH-02`)? | Self-registration as Faculty places the account in `PENDING_APPROVAL` until an Administrator activates/approves it (preventing students from trivially self-assigning faculty privileges). | Impacts registration UX, security model, and initial admin seeding flow. |
| `ASM-05` | **Faculty "Authorized Analysis History" Scope (`FR-RPT-04`):** Beyond documents a Faculty member uploads themselves, how do student documents enter a Faculty member's authorized review scope? | Students can explicitly choose to **share/submit** a document/result to a specific Faculty reviewer (or course code), keeping private self-checks isolated by default. | Defines authorization queries and whether a lightweight "Share with Reviewer" action or Course entity is needed in Step 2. |
| `ASM-06` | **Combined Report Download Format (`FR-RPT-02`):** Which downloadable format is preferred for the Combined Report? | **PDF** (generated in the Spring Boot Java backend) as primary format, or structured JSON/printable HTML export if simpler layout needs are preferred. | Determines backend Java library selection and frontend download handling. |
| `ASM-07` | **React Language Standardization (`JavaScript` vs. `TypeScript`):** The blueprint lists `JavaScript / TypeScript` for React. Which should be primary? | Standardize on **TypeScript** (`.tsx`) for type-safe REST API DTO alignment with Java/Spring Boot (or **JavaScript** `.jsx` if preferred for faster setup). | Sets React project scaffolding, Jest configuration, and typing conventions in Step 2. |
| `ASM-08` | **Synchronous vs. In-Process Async Execution:** Should document analysis (`WF-04`–`WF-07`) run synchronously on upload/trigger or asynchronously via Spring Boot background execution with status polling? | In-process Spring Boot asynchronous execution with REST status polling from the React UI for documents taking several seconds. | Affects HTTP timeout safety, React progress feedback, and `AnalysisJob` state transitions. |
| `ASM-09` | **AI-Content Assessment Implementation Approach (`WF-06`):** Within the Java/Spring Boot backend (without adding a separate Python service), how will probabilistic AI scoring be implemented? | An interpretable pure-Java statistical/stylometric scoring model (measuring features such as lexical diversity/type-token ratio, sentence-length variance/burstiness, n-gram repetition, function-word distributions, and structural uniformity) calibrated against public/synthetic datasets. | Confirms feasibility within the Java/Spring Boot stack and sets realistic empirical expectations for `SC-03`. |
| `ASM-10` | **Default Retention Period (`NFR-PRIV-02`):** What default retention duration should Administrators start with? | Configurable default of `180 days` for uploaded files and extracted text, with immediate user/admin delete option. | Aligns with institutional privacy expectations. |
| `ASM-11` | **React-to-Spring Boot Authentication Mechanism:** How should the decoupled React frontend authenticate against the Spring Boot REST APIs? | **Stateless JWT Bearer tokens** or **HTTP-only session cookies** with explicit CORS allowlisting and CSRF protection. | Determines Spring Boot auth configuration, React API client interceptor behavior, and Playwright auth test setup. |
