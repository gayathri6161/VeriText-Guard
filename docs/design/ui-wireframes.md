# Low-Fidelity UI/UX Wireframes — VeriText Guard

**Document ID:** `DES-UI-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Target Frontend:** React (`TypeScript`) *(Wireframes Only — No React Code Created in Step 4)*

---

## 1. Design Principles & Accessibility Guidelines

1. **Clarity & Responsible Interpretation:** Every analysis view prominently pairs numeric percentages with descriptive badges, corpus-scope explanations, probabilistic AI notices, and a mandatory human-review banner.
2. **Semantic & Accessible Layout:** Logical heading order (`h1` → `h2` → `h3`), explicit form `<label>` associations, keyboard-focusable controls, and color-blind-safe status pills (color always paired with text labels).
3. **Uniform State Handling:** Every screen accounts for Loading, Empty, Error, and Success states cleanly.

---

## 2. Screen Wireframes (12 Screens)

### Screen 1: Landing Page (`/`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]                       [Log In]   [Register]         |
+----------------------------------------------------------------------+
|  Transparent Plagiarism & Probabilistic AI-Content Analysis           |
|  Unified academic document verification for Students & Faculty.      |
|  [ Get Started - Register ]   [ Log In ]                             |
+----------------------------------------------------------------------+
|  [1. Upload & Validate]   [2. Dual Analysis]   [3. Combined Report]  |
|  .txt, .pdf, .docx        Corpus Similarity    Single Downloadable   |
|  Safe intake checks       + Probabilistic AI   Report + History      |
+----------------------------------------------------------------------+
|  Notice: Similarity uses a defined reference corpus (not the open    |
|  internet). AI detection is probabilistic and requires human review. |
+----------------------------------------------------------------------+
```
- **Purpose:** Introduce VeriText Guard, communicate ethical boundaries upfront, and route users to Login or Registration.
- **Main Components:** Top navbar, hero value proposition, 3-step workflow summary cards, ethical scope banner.
- **Navigation:** Links to `/login` and `/register`.
- **User Interactions:** Click `Register` or `Log In`.
- **States:** *Loading:* Instant static/API health check optional. *Empty:* N/A (static informational). *Error:* Banner if backend `/api/v1/health` reports maintenance (`503`). *Success:* Ready navigation.

---

### Screen 2: Registration Page (`/register`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]                                 Already have acct?  |
|                                                  [ Log In ]          |
+----------------------------------------------------------------------+
|                 Create Your VeriText Guard Account                   |
|  Full Name:       [_______________________________]                  |
|  Email Address:   [_______________________________]                  |
|  Password:        [_______________________________] (min rules hint) |
|  Account Role:    (o) Student   ( ) Faculty / Reviewer               |
|                   [Note: Faculty accounts require Admin approval]    |
|                                                                      |
|                   [ Create Account ]                                 |
+----------------------------------------------------------------------+
```
- **Purpose:** Allow Students and Faculty / Reviewers to create accounts (`FR-AUTH-01`, `FR-AUTH-02`).
- **Main Components:** Accessible registration form with inline validation hints and faculty-approval notice.
- **Navigation:** Submits to `POST /api/v1/auth/register`; links to `/login`.
- **User Interactions:** Input name/email/password, select role, submit.
- **States:** *Loading:* Disabled button + spinner ("Creating account..."). *Empty:* Initial blank form with validation prompts. *Error:* Inline field errors (`400`) or duplicate email alert (`409`). *Success:* Student confirmation redirecting to `/login`; Faculty notice stating account is `PENDING_APPROVAL`.

---

### Screen 3: Login Page (`/login`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]                                 Need an account?    |
|                                                  [ Register ]        |
+----------------------------------------------------------------------+
|                       Sign In to VeriText Guard                      |
|  Email Address:   [_______________________________]                  |
|  Password:        [_______________________________]                  |
|                                                                      |
|                       [ Log In ]                                     |
+----------------------------------------------------------------------+
```
- **Purpose:** Authenticate Student, Faculty / Reviewer, and Administrator users (`WF-01`).
- **Main Components:** Email & password inputs, submit button, registration link.
- **Navigation:** Submits to `POST /api/v1/auth/login`; routes to `/student`, `/faculty`, or `/admin`.
- **User Interactions:** Enter credentials and submit.
- **States:** *Loading:* Disabled submit button. *Empty:* Blank form. *Error:* Generic invalid-credential banner (`401`) or inactive/pending-approval notice (`403`). *Success:* Redirects to role-appropriate dashboard.

---

### Screen 4: Student Dashboard (`/student`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]  Dashboard | Upload Document | History   [Alex v]   |
+----------------------------------------------------------------------+
|  Welcome, Alex (Student)                  [ + Upload New Document ]  |
+----------------------------------------------------------------------+
|  [ Total Uploads: 6 ]  [ Completed: 5 ]  [ Processing: 1 ]           |
+----------------------------------------------------------------------+
|  Recent Analyses                                  [ View All -> ]    |
|  Title                   Date        Similarity  AI Band   Actions   |
|  Urban Heat Essay        2026-12-16  4.2% (Low)  Low       [Report]  |
|  Supply Chain Draft      2026-12-15  38.2% (Mod) Moderate  [Report]  |
+----------------------------------------------------------------------+
```
- **Purpose:** Give Students an overview of their own recent uploads, statuses, and quick upload CTA.
- **Main Components:** Role navigation bar, summary metric cards, recent personal analyses table, Upload CTA.
- **Navigation:** Links to `/upload`, `/history`, `/jobs/:jobId`, `/reports/:reportId`.
- **User Interactions:** Click Upload, open a Combined Report, or view full History.
- **States:** *Loading:* Skeleton cards/rows. *Empty:* "You haven't uploaded any documents yet" + prominent Upload button. *Error:* Retryable fetch error banner. *Success:* Populated personal metrics and recent list.

---

### Screen 5: Faculty / Reviewer Dashboard (`/faculty`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]  Dashboard | Upload | Review History     [Dr. K v]  |
+----------------------------------------------------------------------+
|  Faculty / Reviewer Workspace             [ + Upload Document ]      |
|  Scope: Your uploads + student analyses shared with your review scope|
+----------------------------------------------------------------------+
|  [ Own Uploads: 4 ]  [ Authorized Student Reviews: 9 ] [ Active: 0 ] |
+----------------------------------------------------------------------+
|  Recent Authorized Analyses                       [ Full History ->] |
|  Title                 Source         Similarity   AI Band   Actions |
|  Lab Report #2         Shared (Stu)   12.0% (Low)  Moderate  [Review]|
|  Policy Sample         Own Upload     0.0% (None)  Elevated  [Review]|
+----------------------------------------------------------------------+
```
- **Purpose:** Enable Faculty / Reviewers to both upload documents (`FR-DOC-01`) and inspect authorized review results (`FR-RPT-04`).
- **Main Components:** Faculty navbar, explicit scope indicator, summary cards, Upload CTA, recent authorized reviews table.
- **Navigation:** Links to `/upload`, `/history`, `/reports/:reportId`.
- **User Interactions:** Upload document, filter own vs. shared items, open report for human review.
- **States:** *Loading:* Skeleton table. *Empty:* "No uploads or shared student submissions yet." *Error:* API load alert with retry. *Success:* Populated authorized table.

---

### Screen 6: Document Upload Page (`/upload`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]  Dashboard | Upload Document | History   [User v]   |
+----------------------------------------------------------------------+
|  Upload Academic Document for Combined Analysis                      |
|  Document Title (optional):  [____________________________________]  |
|  Course / Context Tag:       [____________________________________]  |
|  +----------------------------------------------------------------+  |
|  |  Drag & drop file here or [ Choose File ]                      |  |
|  |  Accepted: .txt, text-based .pdf, .docx  |  Max size: 10 MB    |  |
|  |  Minimum extracted length: 50 words                            |  |
|  +----------------------------------------------------------------+  |
|  [x] I understand similarity checks use the defined reference corpus |
|      and AI detection is probabilistic requiring human review.       |
|                                                                      |
|  [ Upload & Start Analysis ]                                         |
+----------------------------------------------------------------------+
```
- **Purpose:** Shared upload workflow for both Students and Faculty / Reviewers (`WF-02`–`WF-04`).
- **Main Components:** Metadata inputs, file picker/dropzone, format/size/word rules summary, acknowledgment checkbox, submit button.
- **Navigation:** Calls `POST /api/v1/documents` then `POST /api/v1/documents/{id}/analyze`, routing to `/jobs/:jobId`.
- **User Interactions:** Select file, fill optional title/tag, submit.
- **States:** *Loading:* Upload progress indicator ("Validating and extracting text..."). *Empty:* Ready dropzone. *Error:* Specific diagnostic banners (`409` duplicate upload linking to existing document, `413` >10 MB, `415` bad type/MIME, `422` scanned PDF or <50 words). *Success:* Transition to Processing Status page.

---

### Screen 7: Processing Status Page (`/jobs/:jobId`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]  Dashboard | Upload | History            [User v]   |
+----------------------------------------------------------------------+
|  Analysis Status — "Urban Heat Island Essay"                         |
|  Job ID: j1k2l3m4-...                                                |
|                                                                      |
|  [✓] Upload & Validation    [✓] Text Extraction (152 words)          |
|  [●] Plagiarism Analysis    [●] AI-Content Assessment                |
|  [ ] Combined Report Ready                                           |
|                                                                      |
|  Current Status: PROCESSING ... (auto-refreshing)                    |
+----------------------------------------------------------------------+
```
- **Purpose:** Provide transparent real-time progress across `WF-03`–`WF-08` while polling `GET /api/v1/jobs/{jobId}`.
- **Main Components:** Document title header, step progress tracker, live status badge, action CTA once completed.
- **Navigation:** Auto-links or redirects to `/reports/:reportId` upon `COMPLETED`; links back to `/upload` or `/history`.
- **User Interactions:** Wait for completion, manually refresh, or click "View Combined Report".
- **States:** *Loading:* Active step spinner. *Empty:* N/A (redirects if invalid `jobId` → `404`). *Error:* `FAILED` banner with sanitized `failureCode`/`failureMessage` and "Upload Another Document" button. *Success:* `COMPLETED` badge + "Open Combined Report" button.

---

### Screen 8: Combined Report Page (`/reports/:reportId`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]  Dashboard | History         [ Download Report ]    |
+----------------------------------------------------------------------+
|  ! HUMAN REVIEW REQUIRED: Automated scores are decision-support      |
|    aids only. Plagiarism uses the managed corpus; AI scoring is      |
|    probabilistic and NOT 100% accurate.                              |
+----------------------------------------------------------------------+
|  Document: Supply Chain Draft  | Words: 117 | Analyzed: 2026-12-16   |
+-----------------------------------+----------------------------------+
|  PLAGIARISM ASSESSMENT            |  AI-CONTENT ASSESSMENT           |
|  Similarity: [ 38.2% ] MODERATE   |  AI Likelihood: [ 64.5% ] MOD.   |
|  Corpus: 24 enabled ref docs      |  Signals: Sentence variance,     |
|  Matches:                         |  lexical diversity, repetition   |
|   - VTG-ORG-001 (38.2%) [Excerpt] |  Limitation: Probabilistic only. |
+-----------------------------------+----------------------------------+
|  Feedback / Human Review Note: [Category v] [______________] [Send]  |
+----------------------------------------------------------------------+
```
- **Purpose:** Present unified plagiarism and AI-content findings alongside limitations and report download (`WF-08`, `FR-RPT-01`–`02`).
- **Main Components:** Mandatory warning banner, document metadata header, side-by-side Plagiarism & AI Assessment panels, matched passage snippets, Download button, `UserFeedback` form.
- **Navigation:** Calls `GET /api/v1/reports/{reportId}`, `/download`, and `POST /feedback`.
- **User Interactions:** Expand matched excerpts, download Combined Report, submit feedback note.
- **States:** *Loading:* Report skeleton. *Empty:* "0 matches found in the indexed reference corpus" when similarity is `0%`. *Error:* `403`/`404` access-denied or not-found card. *Success:* Full interactive report + confirmed feedback toast.

---

### Screen 9: Analysis History Page (`/history`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard]  Dashboard | Upload | History            [User v]   |
+----------------------------------------------------------------------+
|  Analysis History                                                    |
|  Search: [___________]  Status: [All v]  From: [____]  To: [____]    |
+----------------------------------------------------------------------+
|  Title               Tag      Date        Status     Sim.%   AI Band |
|  Urban Heat Essay    CS-490   2026-12-16  COMPLETED  0.0%    Low     |
|  Supply Chain Draft  CS-490   2026-12-15  COMPLETED  38.2%   Mod.    |
|  Scanned Notes       --       2026-12-14  FAILED     --      --      |
+----------------------------------------------------------------------+
|  Showing 1-3 of 3                              [< Prev] Page 1 [Next]|
+----------------------------------------------------------------------+
```
- **Purpose:** Role-scoped searchable/paginated history (`FR-RPT-03` Student own; `FR-RPT-04` Faculty authorized).
- **Main Components:** Search/status/date filter bar, paginated results table, per-row View/Download/Delete actions.
- **Navigation:** Links to `/reports/:reportId` or `/jobs/:jobId`.
- **User Interactions:** Filter, paginate, open report, download report, delete own document (`FR-DOC-05`).
- **States:** *Loading:* Table row skeletons. *Empty:* "No analyses match your filters" (with Clear Filters button). *Error:* Error alert banner. *Success:* Paginated list updated cleanly.

---

### Screen 10: Administrator Dashboard (`/admin`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard Admin]  Overview | Users | Jobs | Audit | Config     |
+----------------------------------------------------------------------+
|  System Activity Overview (Metadata-Scoped — No Private Text)        |
|  [ Active Users: 42 ] [ Pending Faculty: 2 ] [ Jobs 24h: 35 ] [Err:1]|
+----------------------------------------------------------------------+
|  Runtime Config Snapshot            Reference Corpus Summary         |
|  Max Upload: 10 MB | Min Words: 50  Enabled Corpus Docs: 24          |
|  Retention: 180 days [Edit Config]  [ Manage Reference Corpus -> ]   |
+----------------------------------------------------------------------+
|  Recent Processing Jobs                         [ Monitor All -> ]   |
|  Job ID       Status      Duration   Failure Code                    |
|  j1k2l3m4...  COMPLETED   3,120 ms   --                              |
|  x9y8z7w6...  FAILED        410 ms   ERR_NO_EXTRACTABLE_TEXT         |
+----------------------------------------------------------------------+
```
- **Purpose:** Give Administrators operational health, pending faculty alerts, job monitoring, and config/corpus links (`FR-ADM-02`, `FR-ADM-04`–`06`).
- **Main Components:** Admin navbar, KPI cards, config & corpus cards, recent `ProcessingJob` table (metadata only).
- **Navigation:** Links to `/admin/users`, `/admin/jobs`, `/admin/audit-logs`, `/admin/config`, `/admin/corpus`.
- **User Interactions:** Inspect job health, click to approve pending faculty or adjust settings.
- **States:** *Loading:* KPI & table skeletons. *Empty:* "No processing jobs recorded yet." *Error:* Admin metrics error alert. *Success:* Live operational overview.

---

### Screen 11: User Management Page (`/admin/users`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard Admin]  Overview | Users | Jobs | Audit | Config     |
+----------------------------------------------------------------------+
|  User Account & Role Management                                      |
|  Search Email/Name: [_________] Role: [All v] Status: [Pending v]    |
+----------------------------------------------------------------------+
|  Name        Email               Role          Status            Act |
|  Dr. Patel   patel@uni.edu       ROLE_FACULTY  PENDING_APPROVAL  [Approve]
|  Alex Rivera alex@uni.edu        ROLE_STUDENT  ACTIVE            [Disable]
+----------------------------------------------------------------------+
```
- **Purpose:** Manage user lifecycle, role assignments, and pending Faculty approvals (`FR-ADM-01`, `ASM-04`).
- **Main Components:** Filter bar, paginated user table, Approve/Activate/Deactivate/Role controls with confirmation modal.
- **Navigation:** Calls `GET /api/v1/admin/users`, `PATCH .../status`, and `PATCH .../role`.
- **User Interactions:** Filter pending faculty, approve/deactivate accounts, update roles.
- **States:** *Loading:* Table skeleton. *Empty:* "No users match current filters." *Error:* Guardrail error (`409` if attempting to deactivate/demote sole active Admin). *Success:* Row status updates + confirmation toast.

---

### Screen 12: Audit Log Page (`/admin/audit-logs`)
```text
+----------------------------------------------------------------------+
| [VeriText Guard Admin]  Overview | Users | Jobs | Audit | Config     |
+----------------------------------------------------------------------+
|  Security & Operational Audit Logs (Read-Only)                       |
|  Action: [All v]  Outcome: [All v]  Actor: [________]  Date: [____]  |
+----------------------------------------------------------------------+
|  Timestamp (UTC)    Actor Role   Action             Outcome  Details |
|  2026-12-16 10:15   ROLE_STUDENT REPORT_DOWNLOADED  SUCCESS  Report  |
|  2026-12-16 10:12   ROLE_STUDENT ACCESS_DENIED      DENIED   403 API |
+----------------------------------------------------------------------+
|  Showing 1-2 of 2                              [< Prev] Page 1 [Next]|
+----------------------------------------------------------------------+
```
- **Purpose:** Chronological, immutable audit trail inspection for Administrators (`FR-ADM-03`).
- **Main Components:** Multi-criteria filter bar, read-only paginated table showing `occurredAt`, `actorRole`, `actionType`, `targetEntityType`/`Id`, `outcome`, `detailsSummary`.
- **Navigation:** Queries `GET /api/v1/admin/audit-logs`.
- **User Interactions:** Filter by action (`LOGIN_FAILED`, `ACCESS_DENIED`, `DOC_DELETED`, etc.), outcome, or date range; paginate.
- **States:** *Loading:* Table skeleton. *Empty:* "No audit events match your filter criteria." *Error:* Retryable fetch error. *Success:* Clean paginated audit stream.
