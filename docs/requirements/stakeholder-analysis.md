# Stakeholder Analysis & User Roles — VeriText Guard

**Document ID:** `REQ-STK-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

---

## 1. Purpose

This document identifies the internal and external stakeholders of **VeriText Guard**, defines the three confirmed system user roles (**Student**, **Faculty / Reviewer**, and **Administrator**), and establishes clear responsibilities, permissions, and communication expectations.

---

## 2. Stakeholder Matrix

| Stakeholder | Category | Primary Interest / Need | Interaction Mode | Success Expectation |
| :--- | :--- | :--- | :--- | :--- |
| **Student** | Primary End User | Check own academic drafts for unintended similarity and AI-like phrasing before formal submission; understand citation gaps. | Web UI / REST Client (`ROLE_STUDENT`) | Simple upload, clear combined report, private personal history, fast turnaround. |
| **Faculty / Reviewer** | Primary End User | Upload academic papers/submissions and review authorized analysis results and combined reports as decision-support evidence. | Web UI / REST Client (`ROLE_FACULTY`) | Accurate corpus matching, transparent probabilistic AI signals, downloadable reports, authorized review history. |
| **Administrator** | Operational User | Govern user accounts, monitor processing health, review security audit logs, manage system configurations and reference corpus. | Admin Web UI / REST API (`ROLE_ADMIN`) | Reliable monitoring, strict RBAC, configurable thresholds/retention, complete audit trail. |
| **Academic Institution / Department** | Sponsoring / Governance Stakeholder | Uphold academic integrity fairly while protecting student data privacy and preventing false accusations. | Policy & Oversight | Ethical disclaimers enforced, human-in-the-loop review required, compliant data handling. |
| **Capstone Development Team** | Delivery Stakeholder | Design, implement, test, document, and demonstrate a complete, maintainable Spring Boot application within capstone timelines. | Codebase, Docs, CI/Tests | Clear requirements, realistic MVP scope, high testability, reproducible benchmarks. |
| **Capstone Evaluators / Advisors** | Review Stakeholder | Assess architectural rigor, requirements traceability, ethical compliance, and empirical testing evidence. | Documentation & Demo | Complete PRD, clean architecture, honest evaluation metrics without fabricated claims. |

---

## 3. Confirmed System User Roles & Responsibilities

All authenticated actions are governed by Role-Based Access Control (RBAC) enforced in the Spring Boot REST backend.

### 3.1 Student (`ROLE_STUDENT`)
**Role Summary:** An academic learner using VeriText Guard to verify their own documents prior to or alongside coursework preparation.

**Confirmed Capabilities & Responsibilities:**
- **Register and Log In:** Create a student account and authenticate securely using credentials.
- **Upload Documents:** Submit supported document files (e.g., PDF, DOCX, TXT) within configured size limits.
- **Initiate Document Analysis:** Trigger the analysis pipeline (text extraction, plagiarism analysis, and AI-content assessment) on their own uploaded documents.
- **View Analysis Results:** Inspect interactive/on-screen summaries showing similarity percentages, matched corpus excerpts, probabilistic AI-content indicators, and interpretation guidance.
- **Download Combined Reports:** Export and download a consolidated report containing both plagiarism and AI-detection assessments.
- **View Own Analysis History:** Access a chronological list of their own past submissions, statuses, and previously generated reports.

**Access Boundaries:**
- Cannot view, download, or query documents, analysis results, or history belonging to other students or faculty.
- Cannot modify reference corpora, system configurations, or user accounts.

---

### 3.2 Faculty / Reviewer (`ROLE_FACULTY`)
**Role Summary:** An instructor, teaching assistant, or academic reviewer authorized to upload documents for evaluation and review analysis outcomes within their authorized scope.

**Confirmed Capabilities & Responsibilities:**
- **Register and Log In:** Register and authenticate into the system (with faculty role governance/verification per institutional policy; see `ASM-03`).
- **Upload Documents:** Directly upload documents (e.g., essays, reports, sample texts) into the platform for verification.
- **Initiate Document Analysis:** Launch the full plagiarism and AI-content analysis workflow on uploaded documents.
- **Review Analysis Results:** Examine detailed similarity matches, AI-content likelihood indicators, and confidence/limitation notices, applying human academic judgment before drawing any conclusions.
- **Download Combined Reports:** Download formatted combined reports for record-keeping or academic review discussions.
- **View Authorized Analysis History:** Access analysis history for documents they uploaded and any submissions explicitly shared with or assigned to their review scope.

**Access Boundaries:**
- Cannot access personal student self-check drafts that have not been shared or submitted into the faculty member's authorized review scope.
- Cannot alter system-wide configuration parameters or view global administrator audit logs.

---

### 3.3 Administrator (`ROLE_ADMIN`)
**Role Summary:** A system operator responsible for user governance, operational visibility, configuration management, and audit compliance.

**Confirmed Capabilities & Responsibilities:**
- **Manage User Accounts:** Create, view, activate, deactivate, and manage roles for Student, Faculty / Reviewer, and Administrator accounts (including approving or verifying Faculty accounts).
- **Monitor System Activities:** Observe platform usage metrics, login/upload activity summaries, and overall system health.
- **View Audit Logs:** Inspect immutable/append-only security and operational audit records (e.g., logins, role changes, deletions, configuration updates, report downloads).
- **Manage Application Configurations:** Configure operational parameters such as maximum upload size, allowed file types, retention periods, and display/flagging thresholds.
- **Monitor Processing Operations:** Track active, queued, completed, and failed document extraction and analysis jobs, and inspect error diagnostics.
- **Manage Reference Corpus (Operational Support):** Add, index, or remove approved public, synthetic, or explicitly consented reference documents used for plagiarism comparison.

**Access Boundaries:**
- Administrator privileges focus on governance, operations, and metadata/logs; full document text inspection should be minimized or audited to protect academic privacy unless required for troubleshooting or compliance.

---

## 4. Role Capability Matrix

| Capability | Student | Faculty / Reviewer | Administrator |
| :--- | :---: | :---: | :---: |
| Register & Log In | Yes | Yes | Yes (provisioned/managed) |
| Upload Documents | Yes | Yes | Optional / Operational (Corpus) |
| Initiate Document Analysis | Yes (own docs) | Yes (own / authorized docs) | Monitor / Manage jobs |
| View Analysis Results | Yes (own docs) | Yes (authorized scope) | Operational metadata / status |
| Download Combined Reports | Yes (own docs) | Yes (authorized scope) | Audit metadata only (unless authorized) |
| View Analysis History | Own history only | Authorized history | System-wide job/activity view |
| Manage User Accounts | No | No | Yes |
| View Audit Logs | No | No | Yes |
| Manage App Configurations | No | No | Yes |
| Monitor Processing Operations | Own job status | Authorized job status | Yes (all operations) |

---

## 5. Ethical & Governance Expectations Across Stakeholders

1. **Both Students and Faculty Upload Documents:** The system explicitly supports document upload and analysis initiation for both `ROLE_STUDENT` and `ROLE_FACULTY`.
2. **Human Judgment Primacy:** Faculty / Reviewers and institutional stakeholders acknowledge that automated plagiarism scores reflect overlap only within the defined reference corpus and that AI-content detection scores are probabilistic estimates requiring human review before any consequential academic decision.
3. **Consent & Privacy:** Students retain visibility over their private self-check uploads; faculty review scope is explicitly bounded by authorization rules (`FR-RPT-04`, `NFR-PRIV-03`).
