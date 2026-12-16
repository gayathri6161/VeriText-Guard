# Success Criteria & Evaluation Strategy — VeriText Guard

**Document ID:** `REQ-SC-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

> [!IMPORTANT]
> **Measurement Status Notice:** This document defines **target evaluation thresholds and measurement protocols** for future implementation and testing phases. **No benchmarks, test results, precision/recall scores, or latency figures have been achieved or measured yet.** Actual measurements will be recorded strictly after empirical testing in later phases.

---

## 1. Testing & Evaluation Strategy Overview

VeriText Guard will be verified across four complementary testing layers using **Jest** and **Playwright** (supplemented where justified by standard Spring Boot backend verification for pure-Java engine logic):

1. **Frontend Unit & Component Testing (Jest):** Isolated testing of React components, client-side form validation, file pre-checks, score/disclaimer rendering, and REST API client state handling.
2. **End-to-End, API & Security Testing (Playwright):** Automated browser and REST API testing across the Dockerized stack covering all 9 workflow stages, PostgreSQL persistence, RBAC/IDOR protections, error handling, and audit logging.
3. **Empirical Detection Evaluation (Controlled Benchmark Datasets):** Quantitative evaluation of plagiarism detection and probabilistic AI-content assessment using **public, synthetic, and explicitly consented datasets** (never unconsented private student work).
4. **Performance & Reliability Benchmarking:** Timed Playwright/REST API execution of document processing, API endpoints, and concurrent request handling under controlled Dockerized test conditions.

---

## 2. Measurable Success Criteria (`SC-01` to `SC-07`)

### `SC-01`: End-to-End Workflow Completion
- **Objective:** Verify that both **Student** and **Faculty / Reviewer** users can complete the entire 9-stage workflow (`WF-01` through `WF-09`) reliably without manual database intervention.
- **Measurement Method:**
  - Execute automated Playwright end-to-end tests (plus Jest component checks) and structured acceptance verification covering: Registration/Login → Document Upload (`.txt`, `.pdf`, `.docx`) → File Validation → Text Extraction → Plagiarism Analysis → AI-Content Assessment → Results Generation → Combined Report Download → Analysis History Retrieval.
  - Test both valid documents and negative edge cases (oversized files, invalid MIME types, empty/image-only PDFs).
- **Target Acceptance Threshold:**
  - `100%` of defined valid happy-path scenarios pass end-to-end across `ROLE_STUDENT` and `ROLE_FACULTY`.
  - `100%` of negative validation test cases fail gracefully with expected HTTP status codes and diagnostic messages.
  - Combined report includes both plagiarism findings and probabilistic AI assessment plus mandatory disclaimers.
- **Current Status:** `Not Yet Measured — Planned for Integration & System Testing`

---

### `SC-02`: Plagiarism Detection Precision, Recall, and F1-Score
- **Objective:** Measure how accurately the plagiarism engine detects copied or lightly modified passages from the **defined reference corpus** without falsely flagging unrelated original texts.
- **Evaluation Dataset (Public / Synthetic / Consented):**
  - Construct a labeled evaluation corpus consisting of:
    - **Reference Corpus Subset:** Curated public-domain/open-license academic excerpts and synthetic baseline essays.
    - **Positive Plagiarism Samples:** Synthetic test documents containing verbatim copies, mosaic/patchwork borrowing, and light lexical edits derived from the reference corpus.
    - **Negative Original Samples:** Independent original human-written (consented/public) and synthetic non-overlapping documents on similar topics.
- **Measurement Method & Formulas:**
  - Treat document-level or passage-level match classification against a calibrated similarity threshold $\tau$:
    - $\text{Precision} = \frac{TP}{TP + FP}$
    - $\text{Recall} = \frac{TP}{TP + FN}$
    - $\text{F1-Score} = 2 \times \frac{\text{Precision} \times \text{Recall}}{\text{Precision} + \text{Recall}}$
  - Record confusion matrix counts ($TP, FP, TN, FN$) across verbatim and modified subsets.
- **Target Acceptance Threshold (To Be Verified Empirically):**
  - Verbatim / near-verbatim corpus matches: Target **Precision ≥ 0.85**, **Recall ≥ 0.85**, **F1-Score ≥ 0.85**.
  - Lightly paraphrased / mosaic test cases: Record actual observed Precision, Recall, and F1-Score transparently (recognizing lexical algorithms have inherent limits on heavy paraphrasing).
- **Current Status:** `Not Yet Measured — Planned for Algorithm Benchmarking`

---

### `SC-03`: AI-Generated Content Detection Evaluation
- **Objective:** Evaluate the probabilistic AI-content assessment module honestly, measuring discrimination capability while explicitly monitoring false positives on genuine human academic writing.
- **Evaluation Dataset (Public / Synthetic / Consented):**
  - Balanced labeled test set composed of:
    - Human-written academic/student-style texts (public open-access / consented samples).
    - Synthetic AI-generated academic texts generated explicitly for benchmark testing (with prompt metadata documented).
    - Mixed/hybrid documents (human text partially edited or extended by AI) for qualitative sensitivity analysis.
- **Measurement Method & Metrics:**
  - Compute thresholded metrics (at defined operating threshold): **Accuracy**, **Precision**, **Recall**, **F1-Score**, and **False Positive Rate (FPR)** on human-written texts.
  - Compute threshold-independent **ROC-AUC** across continuous probabilistic AI-likelihood scores.
  - Verify calibration and confirm that UI/report outputs present probabilistic bands and disclaimers rather than deterministic verdicts.
- **Target Acceptance Threshold (To Be Verified Empirically):**
  - Target **F1-Score ≥ 0.75** and **ROC-AUC ≥ 0.80** on the controlled benchmark test set, with **Human-Text False Positive Rate (FPR) ≤ 15%** (recorded alongside exact dataset composition and failure modes).
  - **Mandatory Rule:** Regardless of test score, the system shall never be represented as 100% accurate.
- **Current Status:** `Not Yet Measured — Planned for Algorithm Benchmarking`

---

### `SC-04`: Document-Processing Time
- **Objective:** Ensure acceptable turnaround from analysis initiation (`WF-03`/`WF-04`) to persisted results (`WF-07`) and report availability (`WF-08`).
- **Measurement Method:**
  - Measure wall-clock elapsed time (ms/s) logged on `AnalysisJob` across standardized test documents of varying lengths (short: ~500 words; medium: ~2,000 words; long: ~5,000 words) across `.txt`, `.pdf`, and `.docx` formats against a representative reference corpus size (e.g., 100–500 indexed reference documents).
  - Report sample size $N$, min, median (p50), p95, and max times.
- **Target Acceptance Threshold:**
  - Median processing time `≤ 10 seconds` and p95 `≤ 20 seconds` for standard documents up to 5,000 words under capstone benchmark conditions.
- **Current Status:** `Not Yet Measured — Planned for Performance Testing`

---

### `SC-05`: API Response Time
- **Objective:** Verify responsive REST API and web page performance for interactive user actions.
- **Measurement Method:**
  - Execute automated Playwright / HTTP API timing tests against representative REST endpoints (`POST /api/.../login`, `GET /api/.../history`, `GET /api/.../results/{id}`, `GET /api/.../admin/audit-logs`, `GET /api/.../reports/{id}/download`) over $N \ge 50$ warm requests per endpoint.
  - Measure p50, p95, and p99 latency in milliseconds.
- **Target Acceptance Threshold:**
  - Non-analysis CRUD/query endpoints: Target median (p50) `≤ 300 ms` and p95 `≤ 800 ms`.
- **Current Status:** `Not Yet Measured — Planned for Performance Testing`

---

### `SC-06`: Error Rate
- **Objective:** Confirm system stability and predictable error handling under valid and concurrent workloads.
- **Measurement Method:**
  - Track HTTP `5xx` server errors and unhandled `AnalysisJob` crashes divided by total requests/jobs executed during the automated integration test suite and multi-user load test run:
    $$\text{Unhandled Error Rate} = \frac{\text{Unexpected } 5xx \text{ Responses or Unhandled Job Crashes}}{\text{Total Valid Requests / Jobs Executed}} \times 100\%$$
  - Distinguish expected `4xx` validation rejections (which should succeed as designed) from unexpected `5xx` failures.
- **Target Acceptance Threshold:**
  - Unexpected `5xx` / unhandled failure rate `< 1%` during benchmark runs (`0%` in core happy-path integration suite).
- **Current Status:** `Not Yet Measured — Planned for System & Load Testing`

---

### `SC-07`: Security and Role-Based Access Testing
- **Objective:** Prove that authentication, RBAC, object-level ownership checks, upload hardening, and audit logging operate as specified.
- **Measurement Method:**
  - Automated Playwright REST API and UI security test matrix testing:
    - Unauthenticated requests to all protected routes/APIs → expect `401` / login redirect.
    - Cross-role access (e.g., `ROLE_STUDENT` calling `/admin/**` or `/faculty/**`) → expect `403`.
    - Horizontal IDOR tests (Student A requesting Student B's document, result, report, or history; Faculty A requesting unshared Student private self-check) → expect `403` or `404` per policy.
    - Upload attack vectors (disguised `.exe` renamed to `.pdf`, path traversal filenames `../../etc/passwd`, oversized payloads, malformed XML/DOCX) → expect rejection (`400`/`413`/`415`/`422`) and safe logging.
    - Password hashing check (confirm BCrypt hash stored in DB, never plaintext) and audit log verification.
- **Target Acceptance Threshold:**
  - `100%` pass rate across the entire security and RBAC test matrix (`0` privilege escalation or IDOR bypasses).
- **Current Status:** `Not Yet Measured — Planned for Security Testing`

---

## 3. Evaluation Reporting Template (For Testing Phase Use)

When Step 4/Testing is executed, actual observed values shall be recorded in a verification report using the following structure:

| Criterion ID | Metric Name | Dataset / Test Scope | Target Threshold | Observed Result | Pass/Fail | Date & Environment |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `SC-01` | Workflow Completion | Integration + Manual UI | 100% happy & negative paths | *Pending Testing* | *Pending* | *TBD* |
| `SC-02` | Plagiarism P / R / F1 | Controlled Corpus Dataset | P ≥ 0.85, R ≥ 0.85, F1 ≥ 0.85 (verbatim) | *Pending Testing* | *Pending* | *TBD* |
| `SC-03` | AI Detection F1 / AUC / FPR | Public/Synthetic/Consented Set | F1 ≥ 0.75, AUC ≥ 0.80, FPR ≤ 15% | *Pending Testing* | *Pending* | *TBD* |
| `SC-04` | Processing Latency | Short / Med / Long Docs | p50 ≤ 10s, p95 ≤ 20s | *Pending Testing* | *Pending* | *TBD* |
| `SC-05` | API Response Time | Core REST Endpoints | p50 ≤ 300ms, p95 ≤ 800ms | *Pending Testing* | *Pending* | *TBD* |
| `SC-06` | Unexpected Error Rate | Integration + Load Run | < 1% unexpected 5xx | *Pending Testing* | *Pending* | *TBD* |
| `SC-07` | Security & RBAC Matrix | Playwright RBAC & Security Suite | 100% matrix pass | *Pending Testing* | *Pending* | *TBD* |
