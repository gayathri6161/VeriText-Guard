# Product Requirements Document (PRD) — VeriText Guard

**Document ID:** `PRD-VTG-001`  
**Project Title:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Project Type:** College Capstone Full-Stack Web Application  
**Version:** 1.0 (Step 1 – Requirements Analysis & PRD Documentation)  
**Status:** Draft Pending User Approval  

---

## Document Navigation

| Document | Focus Area | File |
| :--- | :--- | :--- |
| **Master PRD** | Consolidated product specification & architecture alignment | [PRD.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/PRD.md) |
| **Problem Statement** | Problem definition, gap analysis, and project objectives | [problem-statement.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/problem-statement.md) |
| **Stakeholder Analysis** | Stakeholders, confirmed user roles, and RBAC matrix | [stakeholder-analysis.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/stakeholder-analysis.md) |
| **Functional Requirements** | 9-stage workflow and detailed functional specifications | [functional-requirements.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/functional-requirements.md) |
| **Non-Functional Requirements** | Performance, security, privacy, reliability, and usability | [non-functional-requirements.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/non-functional-requirements.md) |
| **MVP Scope** | MVP boundaries, exclusions, and future enhancements | [MVP-scope.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/MVP-scope.md) |
| **Success Criteria** | Evaluation methodology, metrics, and target thresholds | [success-criteria.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/success-criteria.md) |
| **Implementation Roadmap** | Phased capstone delivery plan post-Step 1 approval | [implementation-roadmap.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/planning/implementation-roadmap.md) |
| **Assumptions & Constraints** | Technical/ethical constraints, limitations, and open items | [assumptions-and-constraints.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/planning/assumptions-and-constraints.md) |

---

## 1. Executive Summary & Problem Statement

Academic integrity workflows frequently suffer from fragmented tooling: separate utilities for plagiarism checking and AI-writing evaluation, high licensing barriers that exclude student self-checking, and opaque outputs that fail to explain algorithmic limitations.

**VeriText Guard** is a full-stack web application designed to help **Students** and **Faculty / Reviewers** analyze academic documents for **both textual similarity** (against a defined, administrator-managed reference corpus) and **probabilistic AI-generated content indicators**, generating unified **Combined Reports** and maintaining role-scoped **Analysis History**, governed by **Administrators**.

*Full analysis:* [problem-statement.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/problem-statement.md)

---

## 2. Project Objectives

1. **Unified Dual-Analysis Pipeline:** Deliver a single web platform performing both plagiarism similarity analysis and probabilistic AI-generated content assessment on uploaded academic documents.
2. **Equal Upload Support for Students & Faculty:** Enable both `Student` and `Faculty / Reviewer` roles to upload documents, initiate analyses, inspect results, and download Combined Reports.
3. **Combined, Transparent Reporting:** Present matched corpus passages, similarity scores, probabilistic AI-content scores/signals, corpus scope notices, and mandatory human-review disclaimers in one downloadable report.
4. **Role-Based Governance & Auditability:** Enforce strict Spring Boot RBAC across Student, Faculty / Reviewer, and Administrator capabilities, backed by audit logging and operational monitoring.
5. **Empirical, Honest Evaluation:** Benchmark detection quality, latency, error rates, and security controls on public, synthetic, and explicitly consented datasets without fabricating claims or results.

---

## 3. Target Users, Stakeholders & Confirmed Roles

VeriText Guard serves three confirmed authenticated user roles alongside institutional and capstone evaluation stakeholders (*see* [stakeholder-analysis.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/stakeholder-analysis.md)):

### 3.1 Student (`ROLE_STUDENT`)
- Register and log in.
- Upload documents and initiate document analysis.
- View analysis results (own documents only).
- Download combined reports (own documents only).
- View their own analysis history.

### 3.2 Faculty / Reviewer (`ROLE_FACULTY`)
- Register and log in (subject to role verification/activation rules).
- Upload documents and initiate document analysis.
- Review analysis results within their authorized scope.
- Download combined reports for authorized documents.
- View authorized analysis history (own uploads plus explicitly shared/assigned review items).

### 3.3 Administrator (`ROLE_ADMIN`)
- Manage user accounts (activation, deactivation, role governance).
- Monitor system activities.
- View audit logs.
- Manage application configurations (upload limits, allowed formats, thresholds, retention settings).
- Monitor processing operations (queued, active, completed, failed jobs) and manage the defined reference corpus.

---

## 4. Core Application Workflow

Every document analysis follows this mandatory nine-stage lifecycle (*detailed in* [functional-requirements.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/functional-requirements.md)):

1. **`WF-01` User Registration / Login:** Authenticate against the Spring Boot backend and establish role context (`ROLE_STUDENT` or `ROLE_FACULTY`, plus `ROLE_ADMIN` console access).
2. **`WF-02` Document Upload:** Student or Faculty / Reviewer uploads a supported document (`.txt`, `.pdf`, `.docx`) with optional title/context metadata.
3. **`WF-03` File Validation:** Validate extension, MIME/signature, size limits, and filename safety.
4. **`WF-04` Text Extraction:** Extract normalized UTF-8 plain text and compute word/character statistics.
5. **`WF-05` Plagiarism Analysis:** Measure textual similarity strictly against the defined, administrator-managed reference corpus (public, synthetic, and explicitly consented texts).
6. **`WF-06` AI-Generated Content Assessment:** Compute probabilistic AI-content likelihood and interpretable linguistic/stylometric indicators.
7. **`WF-07` Results Generation:** Persist unified plagiarism and AI assessment results, metadata, corpus version info, and mandatory ethical disclaimers.
8. **`WF-08` Combined Report:** Generate and download a consolidated report incorporating both plagiarism and AI-content findings.
9. **`WF-09` Analysis History:** Record the completed (or failed) run in the role-scoped history view for future reference and report re-download.

---

## 5. Summary of Functional & Non-Functional Requirements

### 5.1 Functional Requirements Summary
- **Authentication & RBAC (`FR-AUTH-01`–`05`):** Secure registration, faculty role activation governance, login/logout, and strict route/API authorization.
- **Document Intake & Extraction (`FR-DOC-01`–`05`):** Upload support for both Students and Faculty, strict file validation, UTF-8 text extraction for `.txt`/`.pdf`/`.docx`, and user/admin document deletion.
- **Dual Analysis Pipeline (`FR-ANL-01`–`06`):** Triggering and tracking analysis jobs, corpus-bounded plagiarism matching, probabilistic AI assessment, atomic result persistence, graceful error handling, and mandatory human-review notices.
- **Results, Combined Reports & History (`FR-RPT-01`–`04`):** Interactive results screen, downloadable Combined Report (plagiarism + AI), Student private history, and Faculty authorized history.
- **Administration & API (`FR-ADM-01`–`06`, `FR-API-01`–`02`):** User management, activity dashboard, read-only audit log viewer, runtime config management, job monitoring, reference corpus management, REST APIs, and consistent client-server REST contracts.

*Full specification:* [functional-requirements.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/functional-requirements.md)

### 5.2 Non-Functional Requirements Summary
- **Performance (`NFR-PERF-01`–`04`):** Target API p50 ≤ 300 ms / p95 ≤ 800 ms; target document processing p50 ≤ 10 s / p95 ≤ 20 s; paginated PostgreSQL queries. *(Targets to be measured during testing.)*
- **Security (`NFR-SEC-01`–`06`):** BCrypt password hashing, Spring Boot RBAC + object-level IDOR checks, upload hardening, cookie/token/CORS/header protections, externalized secrets, and audit logging.
- **Privacy & Ethics (`NFR-PRIV-01`–`04`):** Data minimization, defined retention/deletion lifecycle, strict isolation of Student self-checks, and mandatory ethical disclaimers.
- **Reliability, Maintainability & Usability (`NFR-REL`, `NFR-MAINT`, `NFR-USAB`):** Transactional integrity, global REST error handling, clean React + Spring Boot layered design, Dockerized reproducibility, automated Jest & Playwright test coverage, and responsive React UI (`JavaScript / TypeScript`).

*Full specification:* [non-functional-requirements.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/non-functional-requirements.md)

---

## 6. Proposed MVP Scope & Future Enhancements

- **MVP Focus:** Delivers the complete 9-stage workflow for Students and Faculty, full Admin governance console, PostgreSQL persistence, Spring Boot REST APIs, React (`JavaScript / TypeScript`) UI, Docker containerization, and automated Jest & Playwright test coverage strictly within the approved blueprint stack.
- **Explicit Exclusions:** No open-internet crawling, no OCR for image-only PDFs, no automated academic penalties, no unapproved frontend/backend frameworks (e.g., Angular, Vue, Python/Node.js backend services), and no external LMS/commercial black-box AI APIs.
- **Future Enhancements:** OCR preprocessing, course/assignment workspaces, semantic cross-lingual similarity, institutional SSO/LTI integration, distributed async worker queues, and bulk batch uploads.

*Full breakdown:* [MVP-scope.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/MVP-scope.md)

---

## 7. Approved Blueprint Technology Stack & Justification

| Layer | Approved Technology | Architectural Justification |
| :--- | :--- | :--- |
| **Frontend** | React, JavaScript / TypeScript | Component-based SPA architecture providing responsive, interactive document upload, result inspection, highlighted corpus matches, and role-scoped history views consuming backend REST APIs. |
| **Backend** | Java, Spring Boot, REST APIs | Mature, strongly typed backend ecosystem offering clean layered architecture, robust multipart file upload handling, text extraction/analysis execution, and structured JSON REST endpoints. |
| **Database** | PostgreSQL | Reliable, ACID-compliant open-source RDBMS supporting relational integrity, indexing, and structured storage for users, documents, reference corpus entries, analysis results, and audit logs. |
| **Testing** | Playwright, Jest | **Jest** provides fast unit and component testing for React (`JavaScript / TypeScript`) modules; **Playwright** provides realistic end-to-end browser, REST API, RBAC, and latency verification across the integrated system. *(Where justified, standard Spring Boot backend test support may supplement pure-Java engine verification.)* |
| **Containerization** | Docker | Ensures consistent, reproducible multi-service packaging and local/demo deployment across the React frontend, Spring Boot REST backend, and PostgreSQL database. |

*Stack Constraint:* Only the approved blueprint technologies above shall be used. Additional frameworks or libraries shall not be introduced without explicit architectural justification.

---

## 8. Data, Privacy & Ethical Governance

VeriText Guard enforces strict technical and ethical guardrails:

1. **Bounded Reference Corpus:** Plagiarism analysis operates strictly over an administrator-managed repository of **public, synthetic, and explicitly consented documents**. The system never claims to search the entire internet.
2. **Probabilistic AI Detection:** AI-content assessment yields probabilistic likelihood estimates and contributing linguistic indicators—never definitive proof or a claim of 100% accuracy.
3. **Mandatory Human Review:** System outputs act solely as decision-support aids. Consequential academic or disciplinary decisions always require human faculty/reviewer evaluation.
4. **Data Privacy, Retention & Deletion:**
   - Only essential user identity and academic document metadata are stored.
   - Student private self-checks remain isolated to the owning student unless explicitly shared for faculty review.
   - Administrators configure retention timelines; users and administrators can delete documents and purge/anonymize extracted text payloads while retaining non-sensitive audit records (`NFR-PRIV-02`).

---

## 9. Security Requirements Summary

- Adaptive password hashing (BCrypt) in the Spring Boot backend (`NFR-SEC-01`).
- Endpoint-level RBAC + service-layer ownership verification to block IDOR (`NFR-SEC-02`).
- Strict upload validation (extension, MIME/magic signature, file size, filename sanitization, parser hardening) (`NFR-SEC-03`).
- Secure session/token handling, explicit CORS allowlisting for the React origin, and standard HTTP security headers (`NFR-SEC-04`).
- Externalized database/environment credentials via environment variables / Docker configuration—zero secrets in version control (`NFR-SEC-05`).
- Comprehensive, tamper-evident audit trail (`NFR-SEC-06`).

---

## 10. Testing, Evaluation Strategy & Success Criteria

All quality and detection metrics will be evaluated empirically during testing phases using public, synthetic, and explicitly consented benchmark datasets (`SC-01` through `SC-07`):
- **End-to-End Workflow (`SC-01`):** 100% pass rate on happy and negative paths for Student and Faculty uploads.
- **Plagiarism Detection (`SC-02`):** Precision, Recall, and F1-Score measured against controlled corpus benchmark (target ≥ 0.85 on verbatim/near-verbatim cases).
- **AI-Content Assessment (`SC-03`):** F1-Score (target ≥ 0.75), ROC-AUC (target ≥ 0.80), and Human False Positive Rate (target ≤ 15%) measured on balanced benchmark sets.
- **Performance & Reliability (`SC-04`–`SC-06`):** Document processing latency (target p50 ≤ 10 s, p95 ≤ 20 s), API response time (target p50 ≤ 300 ms, p95 ≤ 800 ms), and unexpected error rate (< 1%).
- **Security & RBAC (`SC-07`):** 100% pass rate across automated RBAC, IDOR, and upload-security test matrices.

> [!NOTE]
> All numeric figures above represent **target acceptance thresholds**, not observed measurements. Actual results will be recorded only after implementation and benchmark execution.

*Full protocol:* [success-criteria.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/success-criteria.md)

---

## 11. Project Limitations, Assumptions & Roadmap

Key limitations include corpus-bounded plagiarism coverage, lexical limitations on heavy paraphrasing, inherent statistical uncertainty in AI-text detection (especially on short, non-native, or heavily edited prose), and lack of OCR in MVP.

- *Limitations, Constraints & Open Assumptions:* [assumptions-and-constraints.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/planning/assumptions-and-constraints.md)
- *Phased Delivery Plan:* [implementation-roadmap.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/planning/implementation-roadmap.md)
