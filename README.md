# VeriText Guard – AI-Generated Content & Plagiarism Detection System

A full-stack college capstone web application enabling **Students** and **Faculty / Reviewers** to analyze academic documents for both corpus-bounded textual similarity and probabilistic AI-generated content indicators, producing unified **Combined Reports** and role-scoped **Analysis History** under **Administrator** governance.

> [!NOTE]
> **Current Status (Step 5 – Repository & Development Environment Setup):** The monorepo structure, React + TypeScript frontend shell, Spring Boot backend foundation (`/api/v1/health`), PostgreSQL configuration templates, Docker setup, Jest, and Playwright smoke tests are initialized. Authentication, entities, document upload, analysis engines, and business UI pages are intentionally deferred to later steps.

---

## Approved Technology Stack

- **Frontend:** React + TypeScript (built with Vite)
- **Backend:** Java 17 + Spring Boot + REST APIs (built with Maven Wrapper)
- **Database:** PostgreSQL
- **Testing:** Jest + Playwright
- **Containerization:** Docker (optional for local development)

---

## Repository Structure

```text
VeriText-Guard/
├── frontend/           # React + TypeScript SPA, Jest unit tests, Playwright E2E config
├── backend/            # Java 17 + Spring Boot REST foundation & Maven Wrapper
├── docs/               # Requirements, planning, research, data dictionary, and architecture
├── data/sample/        # Curated 24-document synthetic sample dataset & manifest
├── infrastructure/     # Docker Compose configuration
├── scripts/            # PostgreSQL fresh database setup script
├── .env.example        # Environment variable template (placeholders only)
└── .gitignore          # Git exclusions for secrets, builds, and dependencies
```

### Documentation Index
- **Step 1 (Requirements & Planning):** [PRD.md](docs/requirements/PRD.md), [functional-requirements.md](docs/requirements/functional-requirements.md), [implementation-roadmap.md](docs/planning/implementation-roadmap.md)
- **Step 2 (Research):** [existing-tools-analysis.md](docs/research/existing-tools-analysis.md), [research-gap.md](docs/research/research-gap.md)
- **Step 3 (Data & Privacy):** [data-dictionary.md](docs/data/data-dictionary.md), [data-validation-rules.md](docs/data/data-validation-rules.md), [privacy-and-retention.md](docs/data/privacy-and-retention.md)
- **Step 4 (System Design):** [system-architecture.md](docs/design/system-architecture.md), [api-contracts.md](docs/design/api-contracts.md), [mvp-design-freeze.md](docs/design/mvp-design-freeze.md)

---

## Prerequisites (Local Non-Docker Development)

- **Java JDK 17+** (Maven Wrapper `./mvnw` / `mvnw.cmd` is included in `backend/`)
- **Node.js 20+** and **npm**
- **PostgreSQL 14+** (running locally if not using Docker)
- **Docker & Docker Compose** *(optional — only required for containerized startup)*

---

## Local Setup & Startup (Without Docker)

### 1. Configure Environment Variables
Copy `.env.example` to `.env` in the repository root and replace placeholder values with your local credentials (never commit `.env`):

```bash
cp .env.example .env
```

### 2. Create the Fresh PostgreSQL Database
Create the dedicated `veritext_guard_dev` database (no tables are created in Step 5) using [scripts/init-postgres.sql](scripts/init-postgres.sql):

```bash
psql -U postgres -f scripts/init-postgres.sql
```

### 3. Start the Spring Boot Backend
From `backend/` (ensure `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` are exported in your shell):

```bash
cd backend
./mvnw spring-boot:run
```
*(On Windows PowerShell, use `.\mvnw.cmd spring-boot:run`.)*

Verify health endpoint:
- `GET http://localhost:8080/api/v1/health` (`200 OK` when PostgreSQL is reachable; `503 Service Unavailable` if database credentials/instance are not yet active).

### 4. Start the React + TypeScript Frontend
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173`.

Production build check:
```bash
cd frontend
npm run build
```

---

## Docker Development Setup (Optional)

Docker is configured in [infrastructure/docker-compose.yml](infrastructure/docker-compose.yml) using environment variables from your root `.env` file (no secrets are stored in Docker files).

### Start All Services
```bash
docker compose --env-file .env -f infrastructure/docker-compose.yml up --build -d
```

### Check Container Status & Logs
```bash
docker compose --env-file .env -f infrastructure/docker-compose.yml ps
docker compose --env-file .env -f infrastructure/docker-compose.yml logs -f
```

### Stop Services (Preserving PostgreSQL Volume)
```bash
docker compose --env-file .env -f infrastructure/docker-compose.yml down
```

### Stop Services & Remove Persistent Volume
```bash
docker compose --env-file .env -f infrastructure/docker-compose.yml down -v
```

---

## Testing Commands

### Frontend Unit / Component Tests (Jest)
```bash
cd frontend
npm test
```

### End-to-End Smoke Test (Playwright)
Install Playwright browser binaries once if not already installed, then run the smoke test:
```bash
cd frontend
npx playwright install chromium
npm run test:e2e
```
