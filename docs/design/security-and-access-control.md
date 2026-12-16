# Security & Access-Control Design — VeriText Guard

**Document ID:** `DES-SEC-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 4 – System Design & Architecture  
**Aligned Policies:** `NFR-SEC-01`–`06`, `NFR-PRIV-01`–`04`, `DAT-PRV-001`, `DAT-VAL-001`

---

## 1. Authentication Boundaries (`WF-01`)

1. **Public vs. Protected Surface:**
   - **Public Endpoints:** `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/health`.
   - **Protected Endpoints:** Every other `/api/v1/*` endpoint requires a valid, active authenticated principal; missing or expired credentials return `401 Unauthorized`.
2. **Password Protection (`NFR-SEC-01`):** Passwords are never stored, returned in DTOs, or written to logs in plaintext; Spring Boot hashes passwords with adaptive **BCrypt**.
3. **Faculty Onboarding Gate (`FR-AUTH-02`, `ASM-04`):** Self-registered `ROLE_FACULTY` accounts default to `PENDING_APPROVAL` and receive `403 Forbidden` on login until an Administrator activates them (`ACTIVE`), preventing self-granted faculty privilege escalation.
4. **Transport, Cookie & CSRF Hygiene (`ASM-11` Finalized):** Authentication between the React TypeScript SPA and Spring Boot REST APIs uses **`HttpOnly` and `SameSite` session cookies** paired with **CSRF protection** on state-changing requests (`POST`, `PUT`, `PATCH`, `DELETE`), explicit CORS origin allowlisting for the React origin (`NFR-SEC-04`), and standard HTTP security headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`). (`Secure` cookie flag enabled over HTTPS deployments.)

---

## 2. Role-Based Access Control (RBAC)

Every REST controller and service method enforces explicit role checks:

| Endpoint Group | `ROLE_STUDENT` | `ROLE_FACULTY` | `ROLE_ADMIN` |
| :--- | :---: | :---: | :---: |
| `POST /api/v1/documents`, `/analyze` | Own docs | Own docs | Denied (uses `/admin/corpus`) |
| `GET /api/v1/history` | Own docs only | Own + authorized docs | Denied (uses `/admin/jobs` & `/metrics`) |
| `GET /api/v1/reports/{id}*`, `/feedback` | Own reports only | Own + authorized reports | Denied raw report content |
| `PATCH /api/v1/documents/{id}/reviewer` | Own docs only | Denied | Denied |
| `/api/v1/admin/**` | Denied (`403`) | Denied (`403`) | Allowed |

---

## 3. Document Ownership & Student/Faculty Data Isolation (`IDOR` Prevention)

Role checks alone are insufficient; every document, job, result, report, and feedback query enforces **object-level authorization** in the backend service layer (`NFR-SEC-02`):

```text
isAuthorizedForDocument(user, document):
  if user.role == ROLE_STUDENT:
      return document.owner_user_id == user.user_id
  if user.role == ROLE_FACULTY:
      return (document.owner_user_id == user.user_id)
          OR (document.authorized_reviewer_id == user.user_id)
  return false   // ROLE_ADMIN does not read raw student documents via user endpoints
```

- All primary keys are `UUID` v4 (`DES-DB-001`), preventing predictable integer enumeration.
- Student self-check drafts remain strictly private unless explicitly shared with an authorized reviewer (`NFR-PRIV-03`).
- Failed cross-user or cross-role checks return `403 Forbidden` and emit an `ACCESS_DENIED` `AuditEvent`.

---

## 4. Administrator Access Restrictions (`DAT-PRV-001`)

- Administrators manage users (`FR-ADM-01`), view aggregated activity metrics (`FR-ADM-02`), inspect read-only audit logs (`FR-ADM-03`), edit runtime configs (`FR-ADM-04`), monitor `ProcessingJob` status/latency/errors (`FR-ADM-05`), and curate `DatasetProvenance` (`FR-ADM-06`).
- Admin monitoring endpoints return **metadata, counts, UUIDs, timestamps, and sanitized `failure_code` values**—never raw `TextExtractionRecord.extracted_text` or private student `CombinedReport` payloads.
- Guardrail: Admin APIs reject attempts to deactivate or demote the sole remaining active `ROLE_ADMIN` account (`409 Conflict`).

---

## 5. Secure File Storage & Multi-Layer Validation (`DAT-VAL-001`)

1. **Storage Isolation:** Uploaded files are written outside any web-served static root using server-generated UUID paths (`uploads/YYYY/MM/<uuid>.<ext>`). Original user filenames are stored strictly as sanitized display metadata (`DocumentMetadata.original_filename`, proposed max `255` chars).
2. **Pre-Storage & Pre-Extraction Validation:**
   - Reject `0`-byte or whitespace-only files (`400 ERR_EMPTY_FILE`).
   - Reject filenames with `../`, `..\`, null bytes, or control chars (`400 ERR_INVALID_FILENAME`).
   - Enforce `10 MB` configurable limit (`413 ERR_FILE_TOO_LARGE`).
   - Verify extension AND magic-byte/MIME signature for `.txt`, `.pdf`, `.docx` (`415`).
   - Enforce duplicate `sha256_checksum` check per user (`409 ERR_DUPLICATE_UPLOAD`).
   - Harden PDF/DOCX extraction against encrypted files, zip bombs, and XXE (`422`), plus enforce `50`-word minimum (`422`) and configurable upper word/page guard (threshold deferred to testing).

---

## 6. Audit Events (`NFR-SEC-06`)

- `AuditEvent` records are **append-only** from application logic; no `PUT`/`PATCH`/`DELETE` endpoints exist for audit logs.
- Mandatory audited events: `USER_REGISTERED`, `FACULTY_REGISTRATION_PENDING`, `LOGIN_SUCCESS`, `LOGIN_FAILED`, `LOGIN_DENIED`, `DOC_UPLOADED`, `ANALYSIS_STARTED`, `ANALYSIS_COMPLETED`, `ANALYSIS_FAILED`, `REPORT_DOWNLOADED`, `DOC_DELETED`, `ROLE_CHANGED`, `USER_STATUS_CHANGED`, `CONFIG_UPDATED`, `CORPUS_UPDATED`, and `ACCESS_DENIED`.
- **Zero Secrets / Zero Essay Prose:** `details_summary` and `client_context` never record passwords, auth tokens, or document body text.

---

## 7. Data Retention, Deletion & Safe Error Handling

- **Retention & Cascade Deletion (`NFR-PRIV-02`):** Default `180`-day configurable window (`retention_expires_at`). Owner deletion (`DELETE /api/v1/documents/{id}`) or scheduled expiry deletes the binary file at `storage_key` and purges `extracted_text`, `matched_excerpt`, and cached report files while retaining non-sensitive `AuditEvent` records.
- **Sanitized Error Responses (`NFR-REL-01`):** A global Spring Boot exception handler catches unexpected failures and returns the standard JSON error envelope containing `requestId`, `status`, `errorCode`, and a safe message—never stack traces, SQL exceptions, or internal file paths.
- **Secrets Management (`NFR-SEC-05`):** PostgreSQL credentials and signing keys live exclusively in environment / Docker configuration, never in Git.
