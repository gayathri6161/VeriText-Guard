# REST API Contracts (`/api/v1/`) — VeriText Guard

**Document ID:** `DES-API-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Base Path:** `/api/v1` *(Contract Specification Only — No Spring Boot Controllers Implemented in Step 4)*

---

## 1. Cross-Cutting API Conventions

### 1.1 Request Tracing (`requestId`)
Every request receives (or propagates an `X-Request-Id` header) a unique UUID `requestId` echoed in the `X-Request-Id` response header and included inside every error response envelope for diagnostic correlation without exposing stack traces.

### 1.2 Standard Error Response Envelope
```json
{
  "requestId": "req-7c9e6679-7425-40de-944b-e07fc1f90ae7",
  "timestamp": "2026-12-16T10:20:00Z",
  "status": 409,
  "errorCode": "ERR_DUPLICATE_UPLOAD",
  "message": "This document already exists in your uploads.",
  "path": "/api/v1/documents",
  "details": {
    "existingDocumentId": "d4e5f6a7-0000-4000-8000-000000000001"
  }
}
```

### 1.3 Standard Pagination Envelope
List endpoints (`GET /api/v1/history`, `/api/v1/documents`, `/api/v1/admin/users`, `/api/v1/admin/jobs`, `/api/v1/admin/audit-logs`, `/api/v1/admin/corpus`) accept `?page=0&size=20&sort=createdAt,desc` (default `page=0`, `size=20`, max `size=100`):
```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

### 1.4 Authorization & Ownership Rules
- **Unauthenticated calls** to protected endpoints return `401 Unauthorized`.
- **Insufficient role calls** return `403 Forbidden` and emit `ACCESS_DENIED` to `AuditEvent`.
- **Object-level ownership (`IDOR` protection):**
  - `ROLE_STUDENT`: Allowed only when `document.owner_user_id == currentUser.userId`.
  - `ROLE_FACULTY`: Allowed only when `document.owner_user_id == currentUser.userId` OR `document.authorized_reviewer_id == currentUser.userId`.
  - `ROLE_ADMIN`: Restricted to governance, job monitoring, audit logs, configuration, and corpus endpoints; denied raw private document/report content access by default (`DAT-PRV-001`).

---

## 2. Endpoint Contracts by Domain

### 2.1 Authentication (`4` Endpoints)

| Method | Path | Purpose | Required Role | MVP Tier | Success | Error Codes |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `POST` | `/api/v1/auth/register` | Register a Student (`ACTIVE`) or Faculty (`PENDING_APPROVAL`) account | Public | **MVP-Essential** | `201` | `400`, `409` |
| `POST` | `/api/v1/auth/login` | Authenticate user and set `HttpOnly` session cookie (`ASM-11`) | Public | **MVP-Essential** | `200` | `400`, `401`, `403` |
| `POST` | `/api/v1/auth/logout` | Invalidate session & clear `HttpOnly` cookie (CSRF protected) | Any Authenticated | **MVP-Essential** | `204` | `401` |
| `GET` | `/api/v1/auth/me` | Retrieve authenticated user's profile and active role | Any Authenticated | **MVP-Essential** | `200` | `401` |

#### `POST /api/v1/auth/register`
- **Request Fields:** `email` (required, RFC email, max 255), `fullName` (required, 2–120 chars), `password` (required, complexity policy), `requestedRole` (required, `ROLE_STUDENT` or `ROLE_FACULTY`).
- **Response Fields:** `userId`, `email`, `fullName`, `roleName`, `accountStatus`, `message`.
- **Sample Request & Response:**
```json
// Request
{
  "email": "alex.rivera@example.edu",
  "fullName": "Alex Rivera",
  "password": "StrongPassword!2026",
  "requestedRole": "ROLE_STUDENT"
}

// 201 Created
{
  "userId": "11f0a220-1234-4000-8000-000000000001",
  "email": "alex.rivera@example.edu",
  "fullName": "Alex Rivera",
  "roleName": "ROLE_STUDENT",
  "accountStatus": "ACTIVE",
  "message": "Registration successful. You may now log in."
}
```

#### `POST /api/v1/auth/login`
- **Request Fields:** `email` (required), `password` (required).
- **Response Fields:** `userId`, `email`, `fullName`, `roleName`, `accountStatus` *(authentication state carried via `HttpOnly` + `SameSite` session cookie with CSRF protection per `ASM-11`)*.
- **Validation Rules:** Rejects empty email/password (`400`); returns generic message on bad password (`401`); returns `403` if `PENDING_APPROVAL` or `DEACTIVATED`.

---

### 2.2 Document Upload, Listing, Sharing & Deletion (`5` Endpoints)

| Method | Path | Purpose | Required Role | MVP Tier | Success | Error Codes |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `POST` | `/api/v1/documents` | Upload & validate document (`WF-02`–`WF-04`) | `ROLE_STUDENT`, `ROLE_FACULTY` | **MVP-Essential** | `201` | `400`, `401`, `403`, `409`, `413`, `415`, `422` |
| `GET` | `/api/v1/documents` | List permitted documents (paginated, filterable) | `ROLE_STUDENT`, `ROLE_FACULTY` | **MVP-Essential** | `200` | `401`, `403` |
| `GET` | `/api/v1/documents/{documentId}` | Retrieve document details, metadata & extraction summary | Owner or Authorized Reviewer | **MVP-Essential** | `200` | `401`, `403`, `404` |
| `PATCH` | `/api/v1/documents/{documentId}/reviewer` | Explicitly share/revoke document with Faculty reviewer (`ASM-05`) | Document Owner (`ROLE_STUDENT`) | **MVP-Essential** | `200` | `400`, `401`, `403`, `404` |
| `DELETE` | `/api/v1/documents/{documentId}` | Delete document & purge extracted text/report payload | Document Owner | **MVP-Essential** | `204` | `401`, `403`, `404` |

#### `POST /api/v1/documents`
- **Content-Type:** `multipart/form-data`
- **Request Fields:** `file` (required binary: `.txt`, text `.pdf`, `.docx`, `1 byte..10 MB`, filename `<= 255` chars), `documentTitle` (optional, max 200 chars), `courseOrContextTag` (optional, max 80 chars).
- **Response Fields:** `documentId`, `documentTitle`, `originalFilename`, `declaredExtension`, `fileSizeBytes`, `sha256Checksum`, `validationStatus`, `extractionStatus`, `wordCount`, `uploadedAt`.
- **Duplicate Rule (Selected MVP Behavior):** Identical `sha256_checksum` by the same user returns **`409 Conflict`** (`ERR_DUPLICATE_UPLOAD`) with `details.existingDocumentId`.
- **Sample `201 Created` Response:**
```json
{
  "documentId": "d4e5f6a7-0000-4000-8000-000000000001",
  "documentTitle": "Urban Heat Island Essay",
  "originalFilename": "vtg-hum-001-urban-heat-islands.txt",
  "declaredExtension": "txt",
  "fileSizeBytes": 1024,
  "sha256Checksum": "a1b2c3d4e5f6...",
  "validationStatus": "VALIDATED",
  "extractionStatus": "SUCCESS",
  "wordCount": 152,
  "uploadedAt": "2026-12-16T10:15:00Z"
}
```

---

### 2.3 Processing Status & Analysis Trigger (`3` Endpoints)

| Method | Path | Purpose | Required Role | MVP Tier | Success | Error Codes |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `POST` | `/api/v1/documents/{documentId}/analyze` | Enqueue Spring Boot async plagiarism + AI job (`ASM-08`) | Owner or Authorized User | **MVP-Essential** | `202` | `401`, `403`, `404`, `409`, `422` |
| `GET` | `/api/v1/jobs/{jobId}` | Poll `ProcessingJob` status and failure diagnostics (`ASM-08`) | Owner or Authorized Reviewer | **MVP-Essential** | `200` | `401`, `403`, `404` |
| `GET` | `/api/v1/admin/jobs` | Monitor all system processing jobs (metadata only) | `ROLE_ADMIN` | **MVP-Essential** | `200` | `401`, `403` |

#### `GET /api/v1/jobs/{jobId}`
- **Response Fields:** `jobId`, `documentId`, `jobStatus` (`PENDING`, `PROCESSING`, `COMPLETED`, `FAILED`), `createdAt`, `startedAt`, `completedAt`, `durationMs`, `failureCode`, `failureMessage`, `reportId` (when `COMPLETED`).
```json
{
  "jobId": "j1k2l3m4-0000-4000-8000-000000000001",
  "documentId": "d4e5f6a7-0000-4000-8000-000000000001",
  "jobStatus": "COMPLETED",
  "createdAt": "2026-12-16T10:15:03Z",
  "startedAt": "2026-12-16T10:15:04Z",
  "completedAt": "2026-12-16T10:15:07Z",
  "durationMs": 3120,
  "failureCode": null,
  "failureMessage": null,
  "reportId": "r1e2p3o4-0000-4000-8000-000000000001"
}
```

---

### 2.4 Plagiarism & AI Assessment Results (`2` Endpoints)

| Method | Path | Purpose | Required Role | MVP Tier | Success | Error Codes |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `GET` | `/api/v1/jobs/{jobId}/plagiarism-result` | Retrieve corpus-bounded similarity score & matched passages | Owner or Authorized Reviewer | **MVP-Supporting** | `200` | `401`, `403`, `404`, `409` |
| `GET` | `/api/v1/jobs/{jobId}/ai-result` | Retrieve probabilistic AI score, band, signals & disclaimer | Owner or Authorized Reviewer | **MVP-Supporting** | `200` | `401`, `403`, `404`, `409` |

#### `GET /api/v1/jobs/{jobId}/plagiarism-result` (Sample `200 OK`)
```json
{
  "plagiarismResultId": "p1r2e3s4-0000-4000-8000-000000000001",
  "jobId": "j1k2l3m4-0000-4000-8000-000000000001",
  "overallSimilarityPct": 38.20,
  "similarityBand": "MODERATE_SIMILARITY",
  "corpusDocCount": 24,
  "corpusScopeNotice": "Similarity is computed strictly against VeriText Guard's managed reference corpus and does not represent an internet-wide search.",
  "algorithmVersion": "ngram-tfidf-v1.0",
  "matches": [
    {
      "matchId": "m9a8t7c6-0000-4000-8000-000000000001",
      "externalDocCode": "VTG-ORG-001",
      "sourceTitle": "Supply Chain Resilience Strategies",
      "matchSimilarityPct": 38.20,
      "submittedStartOffset": 140,
      "submittedEndOffset": 412,
      "matchedExcerpt": "Building supply chain resilience does not require abandoning cost discipline altogether..."
    }
  ]
}
```

#### `GET /api/v1/jobs/{jobId}/ai-result` (Sample `200 OK`)
```json
{
  "aiResultId": "a1i2r3e4-0000-4000-8000-000000000001",
  "jobId": "j1k2l3m4-0000-4000-8000-000000000001",
  "aiLikelihoodScore": 64.50,
  "likelihoodBand": "MODERATE_LIKELIHOOD",
  "signalBreakdown": {
    "sentenceLengthVariance": 4.20,
    "lexicalDiversity": 0.58,
    "ngramRepetitionIndex": 0.21
  },
  "probabilisticDisclaimer": "AI-content detection is probabilistic and not 100% accurate. Results must not be used as standalone proof of authorship and require human review.",
  "modelVersion": "stylometric-v1.0"
}
```

---

### 2.5 Combined Reports, Analysis History & Feedback (`6` Endpoints)

| Method | Path | Purpose | Required Role | MVP Tier | Success | Error Codes |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `GET` | `/api/v1/jobs/{jobId}/report` | Convenience lookup for Combined Report by `jobId` | Owner or Authorized Reviewer | **MVP-Supporting** | `200` | `401`, `403`, `404`, `409` |
| `GET` | `/api/v1/reports/{reportId}` | Retrieve structured Combined Report JSON (`WF-08`, `ASM-06`) | Owner or Authorized Reviewer | **MVP-Essential** | `200` | `401`, `403`, `404` |
| `GET` | `/api/v1/reports/{reportId}/download` | Download **PDF** Combined Report (`ASM-06`) | Owner or Authorized Reviewer | **MVP-Essential** | `200` | `401`, `403`, `404` |
| `GET` | `/api/v1/history` | Paginated, filterable role-scoped Analysis History (`WF-09`) | `ROLE_STUDENT`, `ROLE_FACULTY` | **MVP-Essential** | `200` | `400`, `401`, `403` |
| `POST` | `/api/v1/reports/{reportId}/feedback` | Submit user/reviewer feedback or human-review note | Owner or Authorized Reviewer | **MVP-Supporting** | `201` | `400`, `401`, `403`, `404` |
| `GET` | `/api/v1/reports/{reportId}/feedback` | List feedback entries on an authorized report | Owner or Authorized Reviewer | **MVP-Supporting** | `200` | `401`, `403`, `404` |

#### `GET /api/v1/history` Query Parameters & Sample Response
- **Query Params:** `page`, `size`, `status` (`COMPLETED`, `FAILED`, etc.), `search` (title/tag filter), `fromDate`, `toDate`.
- **RBAC Scoping:** Server automatically injects `owner_user_id = currentUser.id` for `ROLE_STUDENT`, and `(owner_user_id = currentUser.id OR authorized_reviewer_id = currentUser.id)` for `ROLE_FACULTY`.
```json
{
  "content": [
    {
      "documentId": "d4e5f6a7-0000-4000-8000-000000000001",
      "jobId": "j1k2l3m4-0000-4000-8000-000000000001",
      "reportId": "r1e2p3o4-0000-4000-8000-000000000001",
      "documentTitle": "Urban Heat Island Essay",
      "courseOrContextTag": "CS-490",
      "jobStatus": "COMPLETED",
      "overallSimilarityPct": 38.20,
      "aiLikelihoodScore": 64.50,
      "likelihoodBand": "MODERATE_LIKELIHOOD",
      "analyzedAt": "2026-12-16T10:15:07Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

#### `POST /api/v1/reports/{reportId}/feedback`
```json
// Request
{
  "feedbackCategory": "HUMAN_REVIEW_NOTE",
  "commentText": "Reviewed citation list manually; overlap corresponds to properly cited methodology section."
}

// 201 Created
{
  "feedbackId": "f1e2e3d4-0000-4000-8000-000000000001",
  "reportId": "r1e2p3o4-0000-4000-8000-000000000001",
  "feedbackCategory": "HUMAN_REVIEW_NOTE",
  "commentText": "Reviewed citation list manually; overlap corresponds to properly cited methodology section.",
  "createdAt": "2026-12-16T11:00:00Z"
}
```

---

### 2.6 Administration, User/Role Governance, Config, Corpus & Audit (`10` Endpoints)

| Method | Path | Purpose | Required Role | MVP Tier | Success | Error Codes |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `GET` | `/api/v1/admin/users` | Paginated user directory with role & status filters | `ROLE_ADMIN` | **MVP-Essential** | `200` | `401`, `403` |
| `PATCH` | `/api/v1/admin/users/{userId}/status` | Activate/deactivate user or approve `PENDING_APPROVAL` Faculty (`ASM-04`) | `ROLE_ADMIN` | **MVP-Essential** | `200` | `400`, `401`, `403`, `404`, `409` |
| `PATCH` | `/api/v1/admin/users/{userId}/role` | Update user role (`ROLE_STUDENT`, `ROLE_FACULTY`, `ROLE_ADMIN`) | `ROLE_ADMIN` | **MVP-Essential** | `200` | `400`, `401`, `403`, `404`, `409` |
| `GET` | `/api/v1/admin/metrics` | System activity counts (users, uploads, completed/failed jobs) | `ROLE_ADMIN` | **MVP-Supporting** | `200` | `401`, `403` |
| `GET` | `/api/v1/admin/audit-logs` | Paginated, filterable read-only `AuditEvent` stream | `ROLE_ADMIN` | **MVP-Essential** | `200` | `400`, `401`, `403` |
| `GET` | `/api/v1/admin/config` | Read runtime app settings (`maxUploadBytes`, `minWordCount`, `retentionDays`) | `ROLE_ADMIN` | **MVP-Essential** | `200` | `401`, `403` |
| `PUT` | `/api/v1/admin/config` | Update validated runtime app settings | `ROLE_ADMIN` | **MVP-Essential** | `200` | `400`, `401`, `403` |
| `GET` | `/api/v1/admin/corpus` | List `DatasetProvenance` entries (paginated) | `ROLE_ADMIN` | **MVP-Essential** | `200` | `401`, `403` |
| `POST` | `/api/v1/admin/corpus` | Add approved (`PUBLIC_DOMAIN`, `OPEN_LICENSE`, `SYNTHETIC`, `EXPLICITLY_CONSENTED`) corpus document | `ROLE_ADMIN` | **MVP-Essential** | `201` | `400`, `401`, `403`, `409` |
| `PATCH` | `/api/v1/admin/corpus/{corpusEntryId}` | Enable, disable, or archive a reference corpus entry (`FR-ADM-06`) | `ROLE_ADMIN` | **MVP-Essential** | `200` | `400`, `401`, `403`, `404` |

*(Total across Sections 2.1–2.7: **31** `/api/v1/` endpoints — **25 MVP-Essential** and **6 MVP-Supporting**.)*

#### `GET /api/v1/admin/audit-logs` (Sample `200 OK`)
```json
{
  "content": [
    {
      "auditEventId": "a9u8d7i6-0000-4000-8000-000000000001",
      "occurredAt": "2026-12-16T10:15:08Z",
      "actorUserId": "11f0a220-1234-4000-8000-000000000001",
      "actorRole": "ROLE_STUDENT",
      "actionType": "REPORT_DOWNLOADED",
      "targetEntityType": "CombinedReport",
      "targetEntityId": "r1e2p3o4-0000-4000-8000-000000000001",
      "outcome": "SUCCESS",
      "detailsSummary": "Downloaded combined report"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

---

### 2.7 Health Check (`1` Endpoint)

| Method | Path | Purpose | Required Role | MVP Tier | Success | Error Codes |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `GET` | `/api/v1/health` | Docker container & PostgreSQL readiness check | Public (non-sensitive status only) | **MVP-Essential** | `200` | `503` |

```json
{
  "status": "UP",
  "database": "UP",
  "timestamp": "2026-12-16T10:25:00Z"
}
```

---

## 3. MVP API Scope Prioritization Summary

To prevent silent scope expansion while keeping modular REST contracts documented for future extensions:

| Classification | Count | Endpoints | Rationale |
| :--- | :---: | :--- | :--- |
| **MVP-Essential** | **25** | Auth (`4`), Documents & Sharing (`5`), Analyze/Job Polling/Admin Jobs (`3`), Combined Report JSON & PDF Download + History (`3`), Admin Users/Audit/Config/Corpus (`9`), Health (`1`) | Minimum complete endpoint set required to run `WF-01`–`WF-09` and Step 1 governance end-to-end. |
| **MVP-Supporting** | **6** | `GET /jobs/{jobId}/plagiarism-result`, `GET /jobs/{jobId}/ai-result`, `GET /jobs/{jobId}/report`, `POST/GET /reports/{reportId}/feedback`, `GET /admin/metrics` | Granular sub-views, convenience aliases, reviewer feedback (`UserFeedback`), and KPI rollups whose core data is already covered by `GET /reports/{reportId}`, `/admin/jobs`, and `/admin/users`. |
