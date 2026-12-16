# Implementation Roadmap — VeriText Guard

**Document ID:** `PLN-MAP-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

> [!IMPORTANT]
> **Gate Condition:** Step 1 covers **documentation and planning only**. No application code, database tables, or configuration scaffolding shall be created until the user reviews and explicitly approves Step 1 deliverables.

---

## 1. Phased Delivery Overview

The capstone project is structured into six sequential engineering phases aligned with the approved blueprint stack (**React `JavaScript / TypeScript`**, **Java / Spring Boot / REST APIs**, **PostgreSQL**, **Playwright**, **Jest**, and **Docker**).

```text
[Phase 1: Step 1 — Requirements & PRD] (Current Phase)
   │  Gate: User Approval + Open Assumptions Resolved
   ▼
[Phase 2: Architecture, PostgreSQL Schema, REST Contracts & Docker Scaffolding]
   │
   ▼
[Phase 3: Backend Auth, RBAC, Admin Governance & Document Intake APIs]
   │
   ▼
[Phase 4: Text Extraction, Plagiarism Engine & AI-Content Engine]
   │
   ▼
[Phase 5: React UI, Combined Reporting, History & Jest/Playwright Testing]
   │
   ▼
[Phase 6: Empirical Evaluation, Security Hardening & Dockerized Delivery]
```

---

## 2. Detailed Phase Breakdown

### Phase 1: Requirements Analysis & PRD Documentation *(Current Step 1)*
- **Scope:** Problem statement, stakeholder/role analysis, functional and non-functional requirements, MVP boundary, success criteria/evaluation methodology, assumptions, constraints, and implementation roadmap.
- **Exit Criteria:** All 9 documentation files verified for consistency; user reviews open assumptions and approves transition to Phase 2.

### Phase 2: Architecture Design, Database Schema & Docker Scaffolding
- **Scope:**
  - Confirm open technical assumptions (React JS vs. TS standardization, SPA auth token/cookie pattern, report export format, Java LTS version).
  - Design backend Spring Boot package structure (`controller`, `service`, `repository`, `entity`, `dto`, `security`, `analysis`, `config`, `exception`) and React frontend module structure (`components`, `pages`, `services`, `auth`, `routes`).
  - Define PostgreSQL ER model (`users`, `documents`, `corpus_documents`, `analysis_jobs`, `analysis_results`, `combined_reports`, `audit_logs`, `app_configs`) and REST API contracts.
  - Initialize Spring Boot backend project, React frontend project, Jest/Playwright test harnesses, and Docker container definitions (`Dockerfile`s and Docker Compose configuration for frontend, backend, and PostgreSQL).
- **Exit Criteria:** Architecture & DB design docs approved; Dockerized skeleton services start cleanly and pass health check.

### Phase 3: Authentication, RBAC, Admin Governance & Document Intake (`WF-01`–`WF-03`)
- **Scope:**
  - Implement Spring Boot authentication, BCrypt password hashing, registration/login REST endpoints, and `ROLE_STUDENT` / `ROLE_FACULTY` / `ROLE_ADMIN` access controls.
  - Implement Administrator user management, configuration management, and audit logging REST endpoints.
  - Implement Document Upload (`WF-02`) for both Students and Faculty, plus File Validation (`WF-03`) and storage/retention metadata.
- **Exit Criteria:** Playwright API tests verify RBAC boundaries, invalid login/upload rejections, and audit trail persistence.

### Phase 4: Text Extraction & Dual Analysis Engines (`WF-04`–`WF-07`)
- **Scope:**
  - Implement Text Extraction (`WF-04`) for `.txt`, text-based `.pdf`, and `.docx` with UTF-8 normalization and minimum word count enforcement.
  - Implement Reference Corpus indexing (`FR-ADM-06`) and Plagiarism Similarity Engine (`WF-05`) in Java (shingling/n-gram + cosine/TF-IDF matching with passage attribution).
  - Implement Probabilistic AI-Generated Content Assessment Engine (`WF-06`) in Java (interpretable statistical/stylometric features + calibrated likelihood bands).
  - Implement Results Generation (`WF-07`) with atomic PostgreSQL persistence and mandatory ethical disclaimers.
- **Exit Criteria:** REST API integration checks (and justified Spring Boot backend verification for pure-Java engine calculations) verify extraction, similarity scoring, AI assessment output, and graceful failure handling.

### Phase 5: React UI, Combined Reporting & Analysis History (`WF-08`–`WF-09`)
- **Scope:**
  - Implement Combined Report generator (`WF-08`) unifying plagiarism findings, AI assessment, corpus scope notice, and human-review disclaimer into a downloadable artifact.
  - Build React (`JavaScript / TypeScript`) pages for Login/Registration, Student & Faculty Document Upload, Analysis Results & Disclaimers, Student private Analysis History (`FR-RPT-03`), Faculty authorized Analysis History (`FR-RPT-04`), and Administrator monitoring console.
  - Write **Jest** unit/component tests for React UI logic and **Playwright** end-to-end tests covering all 9 workflow stages (`WF-01`–`WF-09`).
- **Exit Criteria:** Jest and Playwright test suites pass end-to-end across the Dockerized React + Spring Boot + PostgreSQL stack.

### Phase 6: Empirical Testing, Benchmarking & Final Capstone Verification
- **Scope:**
  - Assemble public, synthetic, and explicitly consented evaluation datasets.
  - Execute and record actual measurements for `SC-01` through `SC-07` (workflow completion, plagiarism P/R/F1, AI detection F1/AUC/FPR, processing latency, API latency, error rate, and Playwright RBAC/IDOR security matrix).
  - Perform final documentation polish (`README.md`, Docker run guide, observed benchmark report) and capstone demo preparation.
- **Exit Criteria:** Full Jest and Playwright suites pass against the Dockerized system; observed empirical evaluation report completed honestly with zero fabricated metrics.

---

## 3. Milestone Checklist Summary

| Milestone | Target Deliverable | Verification Gate |
| :--- | :--- | :--- |
| **M1 (Current)** | Complete Step 1 `docs/` suite | User approval of Step 1 |
| **M2** | Architecture, ER Schema, REST Contracts & Docker skeleton | Dockerized services boot + schema review |
| **M3** | Auth, RBAC, Admin & Validated Upload REST APIs | Playwright RBAC & negative upload API tests pass |
| **M4** | Extraction, Plagiarism & AI Engines | Engine verification & analysis API integration tests pass |
| **M5** | React UI, Combined Report, History & Full Test Suite | Jest component tests & Playwright E2E (`WF-01`–`WF-09`) pass |
| **M6** | Benchmarks, Security Audit & Dockerized Demo | `SC-01`–`SC-07` recorded with actual results |
