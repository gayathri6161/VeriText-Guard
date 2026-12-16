# MVP Scope & Future Enhancements — VeriText Guard

**Document ID:** `REQ-MVP-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

---

## 1. Purpose

This document defines the Minimum Viable Product (MVP) boundary for the **VeriText Guard** college capstone project. It separates mandatory MVP deliverables from deferred capabilities and post-capstone enhancements to prevent scope creep while guaranteeing a complete, end-to-end, ethically sound application.

---

## 2. MVP In-Scope Capabilities

### 2.1 User Roles & Access Control
- **Student (`ROLE_STUDENT`):** Register, log in, upload documents, initiate analysis, view results, download combined reports, view own analysis history, delete own uploads.
- **Faculty / Reviewer (`ROLE_FACULTY`):** Register (with admin verification/activation workflow), log in, upload documents, initiate analysis, review authorized results, download combined reports, view authorized analysis history.
- **Administrator (`ROLE_ADMIN`):** Manage user accounts and roles, monitor system activities, view audit logs, manage application configurations, monitor processing operations, and manage the defined reference corpus.

### 2.2 Core 9-Stage Workflow (Mandatory End-to-End)
1. **User Registration / Login (`WF-01`):** Spring Boot authentication and RBAC enforcement.
2. **Document Upload (`WF-02`):** Available to both Students and Faculty / Reviewers via the React web UI and Spring Boot REST API.
3. **File Validation (`WF-03`):** Extension, MIME/signature, size, and integrity checks for `.txt`, text-based `.pdf`, and `.docx`.
4. **Text Extraction (`WF-04`):** Clean UTF-8 plain text extraction, whitespace normalization, and word/character count computation.
5. **Plagiarism Analysis (`WF-05`):** Deterministic textual similarity matching (e.g., n-gram/shingling and TF-IDF/cosine similarity in Java) strictly against the defined, administrator-managed reference corpus (public, synthetic, and explicitly consented documents).
6. **AI-Generated Content Assessment (`WF-06`):** Probabilistic assessment in the Java backend producing an AI-likelihood score/band plus interpretable stylometric/statistical indicators, accompanied by explicit probabilistic limitations.
7. **Results Generation (`WF-07`):** Unified persistence of both plagiarism and AI-content results, processing metadata, and mandatory ethical disclaimers.
8. **Combined Report (`WF-08`):** Downloadable combined report unifying plagiarism findings, AI-content assessment, corpus scope notice, and mandatory human-review disclaimer.
9. **Analysis History (`WF-09`):** Role-scoped history table with status tracking, filtering, and report re-download.

### 2.3 Technical & Operational Deliverables
- **Frontend:** React (`JavaScript / TypeScript`).
- **Backend:** Java, Spring Boot, REST APIs.
- **Database:** PostgreSQL relational schema with indexing and transactional integrity.
- **Testing:** Automated frontend unit/component tests with **Jest** and end-to-end UI, REST API, and RBAC verification with **Playwright** (supplemented by standard Spring Boot backend verification where justified for Java engine logic).
- **Containerization:** Dockerized application services (React frontend, Spring Boot REST backend, PostgreSQL).
- **Governance & Privacy:** Configurable retention/deletion controls, audit logging, and defined dataset provenance.

---

## 3. Explicitly Out-of-Scope for MVP

| Excluded Capability | Reason for Exclusion from MVP |
| :--- | :--- |
| **Live Web / Entire-Internet Plagiarism Crawling** | Technically and legally infeasible for a capstone; violates the bounded-corpus transparency constraint. |
| **OCR for Scanned / Image-Only PDFs** | Requires heavy OCR pipelines outside core text-extraction scope; image-only PDFs will return a clear diagnostic error instead. |
| **Automated Grading or Disciplinary Enforcement** | Violates ethical constraint requiring human review for all consequential academic decisions. |
| **Unapproved Frontend/Backend Frameworks or Microservices (e.g., Angular, Vue, Python/Node.js Backend Services)** | Excluded by confirmed blueprint technology stack decisions (`CON-01`). |
| **LMS Integration (Canvas, Moodle, Blackboard LTI)** | External institutional integration adds unnecessary protocol complexity for MVP. |
| **Multi-Language Cross-Lingual Plagiarism Detection** | MVP focuses on single-language (English) academic prose to allow rigorous evaluation. |
| **External Paid Third-Party AI-Detection APIs** | Introduces external cost, privacy leakage risks for student drafts, and black-box dependencies. |

---

## 4. Future Enhancements (Post-Capstone / Phase 2+)

1. **OCR Support for Scanned Submissions:** Optional integration of OCR preprocessing for image-based PDFs.
2. **Course & Assignment Workspace Grouping:** Structured course rosters allowing students to submit directly to faculty-created assignments rather than manual/explicit share workflows.
3. **Cross-Lingual & Paraphrase-Aware Similarity:** Semantic embedding similarity models (evaluated carefully against latency and resource budgets) to supplement lexical n-gram matching.
4. **LMS & SSO Integration:** SAML 2.0 / OAuth2 institutional Single Sign-On and LTI 1.3 integration with Canvas or Moodle.
5. **Asynchronous Distributed Worker Pool:** Externalized message queue / job workers for high-concurrency campus-wide deployments.
6. **Batch / Bulk Document Upload:** Zip-archive or multi-file batch submission for faculty reviewing entire class cohorts.
7. **Side-by-Side Diff Viewer:** Enhanced UI diff visualization comparing uploaded passages directly alongside matched reference corpus excerpts.
