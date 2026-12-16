# Non-Functional Requirements — VeriText Guard

**Document ID:** `REQ-NFR-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 1 – Requirements Analysis & PRD Documentation  
**Status:** Draft for Approval

---

## 1. Purpose

This document defines the quality attributes, operational constraints, security controls, privacy/ethical safeguards, and maintainability standards for **VeriText Guard**. All numeric performance thresholds listed below are **target design goals to be verified empirically during testing**, not observed results.

---

## 2. Performance & Scalability (`NFR-PERF`)

| ID | Category | Requirement & Target Goal (To Be Measured During Testing) | Verification Method |
| :--- | :--- | :--- | :--- |
| `NFR-PERF-01` | API Response Time | Standard CRUD/query REST endpoints (login, history list, results fetch, admin views) should target a median response time of `≤ 300 ms` and 95th percentile (p95) of `≤ 800 ms` under capstone test load. | Playwright / HTTP REST API timing benchmarks |
| `NFR-PERF-02` | Document Processing Time | End-to-end processing (`WF-03` through `WF-07`) for a typical academic document (e.g., 1,000–5,000 words) against the MVP reference corpus should target `≤ 10 seconds` (median) and `≤ 20 seconds` (p95). | End-to-end timed integration benchmarks |
| `NFR-PERF-03` | Concurrent Load | The system shall handle concurrent capstone-scale usage (target: at least 10–25 concurrent user requests without thread starvation, database connection pool exhaustion, or unhandled timeouts). | Multi-threaded integration / load tests |
| `NFR-PERF-04` | Database Efficiency | History, audit log, and corpus queries shall use server-side pagination and indexed PostgreSQL columns to avoid full-table scans on growing tables. | Query plan review & JPA repository tests |

---

## 3. Security Requirements (`NFR-SEC`)

| ID | Category | Requirement | Verification Method |
| :--- | :--- | :--- | :--- |
| `NFR-SEC-01` | Credential Storage | User passwords shall never be stored or logged in plaintext; the Spring Boot backend shall hash passwords using a strong adaptive hashing algorithm (e.g., BCrypt with appropriate work factor). | Backend verification & DB inspection |
| `NFR-SEC-02` | Role-Based Access Control (RBAC) | All REST endpoints and React routes shall enforce least-privilege RBAC (`ROLE_STUDENT`, `ROLE_FACULTY`, `ROLE_ADMIN`) plus object-level ownership/authorization checks to prevent Insecure Direct Object Reference (IDOR) vulnerabilities. | Playwright RBAC & IDOR API/UI tests |
| `NFR-SEC-03` | File Upload Hardening | File uploads shall validate extension, MIME/magic signature, and size (`FR-DOC-02`), sanitize/replace original filenames when storing on disk or in DB, and prevent path traversal (`../`) or parser-bomb/XXE attacks during text extraction. | Negative upload & API security tests |
| `NFR-SEC-04` | Session, Token & Web Protection | Authentication mechanisms between the React frontend and Spring Boot REST APIs shall enforce appropriate protections (e.g., `HttpOnly`/`SameSite` cookies with CSRF protection or secured bearer tokens, explicit CORS origin allowlisting, and standard HTTP security headers such as `X-Content-Type-Options` and `X-Frame-Options`). | Playwright & REST API security tests |
| `NFR-SEC-05` | Configuration & Secrets Hygiene | Database credentials and application secrets shall be externalized via environment variables (including Docker environment configuration), never hardcoded or committed to version control. | Repository & Docker config inspection |
| `NFR-SEC-06` | Audit Logging Integrity | Security-relevant events (login success/failure, registration, role modification, unauthorized access attempt, upload, deletion, config change, report download) shall be recorded with timestamp, actor, action, and resource ID without logging sensitive secrets or raw passwords. | Integration tests on audit service |

---

## 4. Data, Privacy & Ethical Requirements (`NFR-PRIV`)

| ID | Category | Requirement | Verification Method |
| :--- | :--- | :--- | :--- |
| `NFR-PRIV-01` | Data Minimization & Consent | Only personal data required for authentication, authorization, and academic provenance (name, email/username, role) shall be collected. Test/corpus datasets shall consist strictly of public, synthetic, or explicitly consented documents. | Data model & dataset provenance review |
| `NFR-PRIV-02` | Retention & Deletion Policy | Uploaded files, extracted text, and analysis reports shall follow an administrator-configurable retention policy (e.g., default 180 days or end-of-term purge) and support user/admin-initiated deletion (`FR-DOC-05`) that removes or anonymizes associated text payloads while preserving required minimal audit metadata. | Functional & data lifecycle tests |
| `NFR-PRIV-03` | Tenant / Role Data Isolation | Student self-check uploads shall remain private to the owning student unless explicitly shared/submitted for faculty review. Faculty access is strictly scoped to authorized history (`FR-RPT-04`). | RBAC & ownership boundary tests |
| `NFR-PRIV-04` | Ethical AI & Corpus Disclaimers | Every analysis view and Combined Report shall explicitly communicate: (a) plagiarism similarity is bounded to VeriText Guard's defined reference corpus (not the entire internet), (b) AI-content detection is probabilistic and not 100% accurate, and (c) human review is mandatory before any consequential academic decision. | UI & Report template verification |

---

## 5. Reliability & Availability (`NFR-REL`)

| ID | Category | Requirement | Verification Method |
| :--- | :--- | :--- | :--- |
| `NFR-REL-01` | Graceful Error Handling | Unhandled exceptions shall be caught by global Spring Boot REST exception handlers, returning consistent JSON error responses without exposing stack traces or internal DB schema details to the React client or end users. | Playwright & API negative tests |
| `NFR-REL-02` | Transactional Consistency | Database updates spanning documents, analysis jobs, results, and audit records shall use Spring transactional boundaries (`@Transactional`) to prevent orphaned or half-written records. | Integration tests with simulated failures |
| `NFR-REL-03` | Operational Reliability | Failed text extraction or analysis on one document shall mark only that job as `FAILED` while keeping the web application and other users' workflows operational. | Fault-injection integration tests |

---

## 6. Maintainability & Testability (`NFR-MAINT`)

| ID | Category | Requirement | Verification Method |
| :--- | :--- | :--- | :--- |
| `NFR-MAINT-01` | Modular Architecture & Containerization | Code shall follow clear separation of concerns across the React (`JavaScript / TypeScript`) frontend and the Spring Boot REST backend (REST Controllers, Business Services, Plagiarism Engine, AI Assessment Engine, Report Generator, Persistence, and Domain Entities), packaged reproducibly via Docker. | Code, Docker & architecture review |
| `NFR-MAINT-02` | Automated Testing Discipline | Frontend components and client utilities shall be covered by automated **Jest** tests, and end-to-end workflows, API contracts, and RBAC rules shall be covered by automated **Playwright** suites (supplemented where justified by standard Spring Boot backend verification for pure-Java engine logic). | Jest & Playwright test reports |
| `NFR-MAINT-03` | REST Contract & Docker Reproducibility | REST API contracts between React and Spring Boot shall stay synchronized, and the full stack (React, Spring Boot, PostgreSQL) shall build and boot consistently inside Docker containers. | Contract check & Docker container startup verification |

---

## 7. Usability & Frontend Constraints (`NFR-USAB`)

| ID | Category | Requirement | Verification Method |
| :--- | :--- | :--- | :--- |
| `NFR-USAB-01` | Responsive React UI | All application views (Login, Register, Upload, Results, History, Admin Console) shall be implemented in **React (`JavaScript / TypeScript`)**, rendering cleanly on desktop and tablet/mobile viewports. | Playwright viewport & UI inspection |
| `NFR-USAB-02` | Frontend Stack Adherence & Accessibility | The frontend shall be implemented strictly with React (`JavaScript / TypeScript`) without introducing unapproved frontend frameworks, maintaining semantic HTML structure and keyboard accessibility. | Dependency inspection & Playwright accessibility/UI checks |
| `NFR-USAB-03` | Interpretability of Results | Plagiarism percentages and probabilistic AI-likelihood scores shall use clear labels, color-blind-safe visual indicators (paired with explicit text labels), and concise explanatory guidance so non-technical users can interpret results responsibly. | UI usability walkthrough |
