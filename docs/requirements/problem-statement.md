# Problem Statement & Project Objectives — VeriText Guard

**Document ID:** `REQ-PS-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

---

## 1. Background & Context

Academic institutions increasingly face dual challenges in upholding academic integrity: traditional textual plagiarism (verbatim copying, mosaic borrowing, or lightly paraphrased reuse of existing sources) and the widespread availability of generative AI tools capable of producing fluent, human-like academic prose.

In many college and university environments, students and faculty members lack a unified, transparent, self-hosted or institutionally controlled tool that evaluates a single document for **both** textual similarity against a curated reference corpus **and** probabilistic indicators of AI-generated writing, while presenting results in an interpretable, auditable format. Existing commercial tools are often costly, opaque ("black-box" scores), inaccessible to students for self-checking prior to submission, or split across separate plagiarism and AI-checking workflows.

**VeriText Guard** addresses this gap as a full-stack college capstone web application designed to provide an integrated, transparent, role-governed document analysis workflow built on a maintainable Java and Spring Boot architecture.

---

## 2. Problem Statement

Students and academic reviewers currently lack a unified, accessible, and transparent academic document verification platform that:

1. **Combines Plagiarism and AI-Content Assessment:** Separate tools force users to run two disconnected checks and manually reconcile outputs instead of reviewing one combined, structured report.
2. **Supports Self-Review and Academic Review:** Both **Students** (for pre-submission self-assessment and learning proper attribution) and **Faculty / Reviewers** (for evaluating submitted or reference documents) need the ability to upload documents, initiate analyses, and download combined reports under strict role-based boundaries.
3. **Maintains Transparency and Ethical Rigor:** Many existing AI detectors present binary or overconfident verdicts without explaining that AI detection is inherently probabilistic, or imply universal coverage of all published literature when similarity checking is actually bounded by an indexed corpus.
4. **Provides Operational Governance and Auditability:** Academic administrators need visibility into user accounts, processing operations, system configuration, and security audit logs without exposing private student documents unnecessarily.

Without such a system, institutions either rely on fragmented manual inspection or risk making consequential academic integrity decisions based on uncalibrated, non-transparent outputs.

---

## 3. Target Gap & Proposed Solution Summary

VeriText Guard provides a web-based platform built with **React (JavaScript / TypeScript), Java, Spring Boot, REST APIs, PostgreSQL, and Docker** (verified with **Playwright** and **Jest**) that executes a structured nine-stage workflow:

`User Registration/Login → Document Upload → File Validation → Text Extraction → Plagiarism Analysis → AI-Generated Content Assessment → Results Generation → Combined Report → Analysis History`

Key design commitments:
- **Bounded, Defined Plagiarism Corpus:** Plagiarism similarity is computed strictly against a defined, administrator-managed reference corpus (comprising public, synthetic, and explicitly consented academic texts), never falsely claiming coverage of the entire internet.
- **Probabilistic AI Assessment with Mandatory Human Review:** AI-generated content assessment reports probabilistic likelihood bands and observable linguistic signals, explicitly prohibiting automated academic penalties and requiring human review for any consequential academic decision.
- **Role-Based Governance:** Enforces separation of privileges among **Student**, **Faculty / Reviewer**, and **Administrator** roles.

---

## 4. Project Objectives

### 4.1 Primary Functional Objectives
1. **Unified Document Analysis Pipeline:** Implement an end-to-end pipeline enabling both Students and Faculty / Reviewers to upload supported academic documents, extract plain text reliably, execute both plagiarism similarity analysis and AI-content assessment, and inspect combined results.
2. **Combined Reporting & Traceability:** Generate a downloadable Combined Report containing document metadata, plagiarism similarity score and matched corpus excerpts, probabilistic AI-content assessment score and signal breakdown, ethical interpretation disclaimers, and timestamped provenance.
3. **Role-Specific History & Governance:** Provide Students with access to their own analysis history, Faculty / Reviewers with access to authorized analysis history, and Administrators with account management, configuration controls, processing monitoring, and audit logs.
4. **Documented REST API:** Expose clean, role-protected REST API endpoints consumed by a responsive React (`JavaScript / TypeScript`) web interface.

### 4.2 Technical & Quality Objectives
5. **Maintainable Modular Architecture:** Build a clean, testable React frontend and Spring Boot REST backend backed by PostgreSQL, containerized with Docker, and verified with automated Jest and Playwright test suites.
6. **Security & Privacy by Design:** Enforce Spring Boot authentication and RBAC authorization, strict file validation, data retention/deletion controls, and audit logging.
7. **Empirical Evaluation Without Fabricated Claims:** Evaluate plagiarism and AI-detection components against public, synthetic, and explicitly consented datasets using defined evaluation protocols (precision, recall, F1-score, processing time, API latency, error rate), recording actual observed measurements during testing rather than inventing results.

---

## 5. Out-of-Scope Boundaries (High-Level)

To keep the capstone project focused, verifiable, and ethically sound, VeriText Guard explicitly **does not**:
- Crawl or index the open internet for plagiarism detection.
- Claim 100% accuracy or deterministic proof of AI authorship.
- Automatically assign failing grades, disciplinary flags, or academic sanctions without human review.
- Replace institutional Learning Management Systems (LMS) in the MVP phase.

*(See [MVP-scope.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/requirements/MVP-scope.md) and [assumptions-and-constraints.md](file:///c:/Users/laksh/OneDrive/Desktop/VeriText-Guard/docs/planning/assumptions-and-constraints.md) for full details.)*
