# MVP Design Freeze & Traceability Verification — VeriText Guard

**Document ID:** `DES-FRZ-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Status:** Finalized Step 4 Architectural Baseline (Ready for Step 5 Upon Approval)

---

## 1. Design Freeze Scope Summary

This document confirms that the Step 4 system design (`docs/design/`) implements **only** the approved MVP scope from Step 1, addresses the workflow and transparency gaps identified in Step 2, conforms strictly to the Step 3 conceptual data model and validation rules (`HTTP 409` duplicate-upload rule, `10 MB` configurable limit, `50`-word minimum), and locks the approved technology stack:

| Stack Layer | Approved Technology (Frozen) | Verification |
| :--- | :--- | :--- |
| **Frontend** | React (**TypeScript**) | 12 low-fidelity wireframes consuming `/api/v1/*` (`DES-UI-001`) |
| **Backend** | Java, Spring Boot, REST APIs | 11 logical components; 31 `/api/v1/` contracts (`25` MVP-Essential, `6` MVP-Supporting) (`DES-ARC-001`, `DES-API-001`) |
| **Database** | PostgreSQL | 13 logical entities, PK/FK, indexes & transactions (`DES-ER-001`, `DES-DB-001`) |
| **Testing** | Playwright, Jest | Planned for UI/E2E/API/RBAC & component testing (`SC-01`–`SC-07`) |
| **Containerization** | Docker | Logical 3-container + volume topology (`DES-ARC-001`) |

**Scope Guardrail Confirmation:** Zero unapproved MVP features (no open-internet crawling, no OCR, no automated penalties, no external LMS/commercial APIs, no unapproved backend languages) were added.

---

## 2. Cross-Step Consistency & Traceability Matrix

| Source Requirement / Finding | Step 4 Design Artifact Addressing It |
| :--- | :--- |
| **3 Roles (`Student`, `Faculty / Reviewer`, `Administrator`)** | `DES-UC-001` (Use-case diagram & matrix), `DES-SEC-001` (RBAC), `DES-UI-001` (role dashboards) |
| **Both Student & Faculty Upload Documents (`FR-DOC-01`)** | `DES-UC-001` (`UC-02`), `DES-API-001` (`POST /api/v1/documents`), `DES-UI-001` (Screen 6) |
| **9-Stage Core Workflow (`WF-01`–`WF-09`)** | `DES-WF-001` (Parts A & B), `DES-ARC-001` (Component pipeline) |
| **Step 2 Research Gaps (Unified Flow & Combined Report)** | `DES-RPT-001` (Single Combined Report combining plagiarism + probabilistic AI + disclaimers) |
| **Step 3 13 Logical Entities (`data-dictionary.md`)** | `DES-ER-001` (All 13 entities + cardinalities), `DES-DB-001` (PostgreSQL mapping & indexes) |
| **Step 3 Duplicate Upload (`HTTP 409 Conflict`)** | `DES-WF-001` (Parts B & C), `DES-API-001` (`POST /api/v1/documents`), `DES-SEC-001`, `DES-UI-001` |
| **Step 3 Privacy, Retention (`180` days) & Isolation** | `DES-DB-001` (Cascade purge), `DES-SEC-001` (IDOR & metadata-scoped Admin rules) |
| **Ethical Constraints (Corpus Scope, Probabilistic AI, Human Review)** | `DES-RPT-001` (Sections 2, 3, 7), `DES-UI-001` (Screen 6 & Screen 8 banners) |

---

## 3. Finalized Step 4 Design Decisions (All 11 Decisions Resolved)

All previously unresolved design choices from Steps 1–4 have been finalized without modifying approved Steps 1–3 documentation:

| # | Decision ID | Finalized Architectural Decision | Step 4 Artifacts Updated |
| :---: | :--- | :--- | :--- |
| **1** | `ASM-04` | **Faculty Account Approval:** Faculty accounts require Administrator approval and default to `PENDING_APPROVAL` on registration. | `DES-ARC-001`, `DES-WF-001`, `DES-API-001`, `DES-SEC-001`, `DES-UI-001` |
| **2** | `ASM-05` | **Faculty Review Isolation:** Faculty can review only their own uploaded documents and documents explicitly shared with them by the document owner (`PATCH /api/v1/documents/{id}/reviewer`). | `DES-ARC-001`, `DES-UC-001`, `DES-API-001`, `DES-SEC-001` |
| **3** | `ASM-06` | **Combined Report Format:** **PDF** is the primary downloadable Combined Report format (`GET /api/v1/reports/{id}/download`), while internal report data stays structured in PostgreSQL and JSON (`GET /api/v1/reports/{id}`) for UI rendering and future integrations. | `DES-ARC-001`, `DES-RPT-001`, `DES-API-001` |
| **4** | `ASM-07` | **Frontend & Backend Languages:** React frontend standardized on **TypeScript**; backend remains **Java with Spring Boot**. | `DES-ARC-001`, `DES-UI-001`, `DES-SEC-001` |
| **5** | `ASM-08` | **Execution Mode:** **Spring Boot asynchronous processing** with `ProcessingJob` status polling (`GET /api/v1/jobs/{jobId}`) for the initial MVP. | `DES-ARC-001`, `DES-WF-001`, `DES-API-001`, `DES-UI-001` |
| **6** | `ASM-09` | **AI-Content Assessment Baseline:** Transparent, explainable **statistical/stylometric Java baseline** with documented limitations, zero claims of definitive authorship or guaranteed accuracy, and a replaceable component boundary for future upgrades. | `DES-ARC-001`, `DES-RPT-001` |
| **7** | `ASM-10` | **Data Retention Window:** Retained configurable **180-day** retention period with owner/admin deletion cascade. | `DES-ARC-001`, `DES-DB-001`, `DES-SEC-001` |
| **8** | `ASM-11` | **SPA-to-REST Authentication:** **`HttpOnly` cookie-based authentication** with appropriate **CSRF protection** and React-origin CORS allowlisting. | `DES-ARC-001`, `DES-WF-001`, `DES-API-001`, `DES-SEC-001` |
| **9** | `VAL-01` | **Original Filename Limit:** Proposed original filename cap set to **255 characters** (`VARCHAR(255)`). | `DES-ARC-001`, `DES-API-001`, `DES-SEC-001` |
| **10** | `VAL-02` | **Upper Word/Page Threshold:** Kept **configurable**; exact numeric value is not invented here and will be determined through later performance and security testing. | `DES-ARC-001`, `DES-DB-001`, `DES-SEC-001` |
| **11** | `API-SCOPE` | **API MVP Prioritization:** All **31** `/api/v1/` contracts remain documented, explicitly partitioned into **25 MVP-Essential** endpoints and **6 MVP-Supporting** endpoints to prevent silent MVP scope expansion. | `DES-API-001`, `DES-FRZ-001` |
