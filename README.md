# VanguardHR — AI-Powered Recruitment Platform

<p align="center">
  <strong>A multi-tenant recruitment workspace that combines intelligent candidate evaluation, AI-assisted hiring workflows, and recruiter analytics.</strong>
</p>

<p align="center">
  <a href="https://vanguard-hr-f25u.vercel.app">Live Demo</a> •
  <a href="https://github.com/GauriKansal6533/VanguardHR">GitHub Repository</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-orange?logo=openjdk" alt="Java 21"/>
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1.1-brightgreen?logo=springboot" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/React-Vite-blue?logo=react" alt="React"/>
  <img src="https://img.shields.io/badge/PostgreSQL-Database-4169E1?logo=postgresql" alt="PostgreSQL"/>
  <img src="https://img.shields.io/badge/AI-Gemini-8E75B2" alt="Gemini AI"/>
</p>

---

## Overview

VanguardHR is a full-stack, AI-powered recruitment platform designed to help recruiters manage candidates, evaluate job fit, and streamline hiring workflows from a centralized workspace.

Instead of relying entirely on manual resume screening, the platform combines skill-based matching, text similarity, AI-generated interview questions, resume insights, and recruitment analytics.

It is built around a multi-tenant architecture, with organization-level data isolation and JWT-based authentication.

**Live Application:** https://vanguard-hr-f25u.vercel.app

---

## Product Preview

### Dashboard

![Dashboard](docs/assets/dashboard.png)

### Candidate Evaluation

![Candidate Evaluation](docs/assets/evaluation.png)

### Recruitment Pipeline

![Recruitment Pipeline](docs/assets/pipeline.png)

### Candidate Comparison

![Candidate Comparison](docs/assets/compare.png)

### Recruitment Analytics

![Recruitment Analytics](docs/assets/analytics.png)

### Interview Room (Blind Mode)

![Interview Room (Blind Mode)](docs/assets/interview-room.png)

<details>
<summary><strong>More screenshots</strong></summary>

### Login

![Login](docs/assets/login.png)

### Candidates

![Candidates](docs/assets/candidates.png)

### Job Profiles

![Job Profiles](docs/assets/job-profiles.png)

</details>

## Key Features

### 1. Candidate Management
- Add and manage candidate profiles.
- Upload individual resumes in PDF format.
- Support bulk candidate imports through ZIP uploads.
- Track import progress and candidate information.
- Search and filter candidates.

### 2. Intelligent Candidate Matching
- Evaluate candidates against job profiles.
- Combine text similarity and skill coverage.
- Calculate a weighted matching score.
- Identify matched and missing skills.
- Provide a skill-gap summary to support recruiter decisions.

**Matching approach:**
- Text similarity (TF-IDF cosine): 60%
- Skill coverage: 40%

### 3. AI-Assisted Recruitment
- Generate interview questions based on candidate evaluations.
- Generate resume insights and summaries.
- Identify candidate strengths and potential risks.
- Process AI tasks asynchronously.

- Run practice interviews in an Interview Room with microphone support.
- Get live follow-up question hints and an AI scorecard from the Live Copilot (speech-to-text in Chrome or Edge).

### 4. Recruitment Workflow
- Manage candidate evaluation decisions.
- Track evaluation status.
- Use a Kanban-style recruitment workflow.
- Maintain recruitment activity history.
- Compare candidates.
- Demo inbox with sample candidate emails (no real mail server is connected).

### 5. Recruitment Analytics
- Hiring funnel insights.
- Time-to-hire analysis.
- Skill distribution and radar visualizations.
- Missing-skill analysis.

### 6. Security and Multi-Tenancy
- JWT-based authentication.
- Organization-level tenant isolation.
- Tenant-aware database access.
- Blind recruitment mode.
- Resume prompt-injection detection.
- Protection against hidden text in uploaded resumes.

### 7. Real-Time Experience
- Server-Sent Events (SSE) for notifications.
- Background processing for AI operations and imports.
- WebSocket-powered live interview copilot.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React, Vite, JavaScript |
| Backend | Java 21, Spring Boot |
| Security | Spring Security, JWT |
| Database | PostgreSQL (production), H2 (local), Hibernate/JPA |
| AI Integration | Spring AI, Google Gemini |
| Resume Processing | Apache PDFBox |
| Real-Time Communication | SSE, WebSocket |
| Build Tool | Maven, npm |
| Deployment | Vercel, Render |
| Database Hosting | Neon PostgreSQL |
| Version Control | Git, GitHub |

---

## System Architecture

```mermaid
flowchart TD
    A[Recruiter] --> B[React + Vite Frontend]
    B --> C[Spring Boot REST API]
    C --> D[JWT Authentication]
    D --> E[Multi-Tenant Application Layer]
    E --> F[PostgreSQL Database]
    E --> G[Candidate Matching Engine]
    E --> H[Background Job Processing]
    H --> I[Google Gemini AI]
    C --> J[SSE Notifications]
    C --> K[WebSocket Interview Copilot]
    K --> I
```

### Architecture Highlights

- Frontend and backend are independently deployed.
- REST APIs handle application operations.
- JWT authentication protects application endpoints.
- Tenant-aware persistence separates organization data.
- Background workers handle time-consuming operations.
- AI functionality is integrated through Google Gemini.

---

## Project Structure

```text
VanguardHR/
│
├── vanguard-hr/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
│   ├── Dockerfile
│   └── pom.xml
│
├── vanguardhr-frontend/
│   ├── src/
│   ├── public/
│   ├── package.json
│   └── vercel.json
│
├── docs/
│   └── assets/
│
└── README.md
```

---

## Running Locally

### Prerequisites

- Java 21
- Node.js (20.19+ or 22.12+) and npm
- Git
- A Google Gemini API key

No database setup or Maven install is needed: the default profile uses an in-memory H2 database with demo data, and the Maven wrapper is included. Data resets when the backend restarts.

### 1. Clone the repository

```bash
git clone https://github.com/GauriKansal6533/VanguardHR.git
cd VanguardHR
```

### 2. Start the backend

```bash
cd vanguard-hr
export GEMINI_API_KEY=your_gemini_api_key
export JWT_SECRET=a_random_string_of_at_least_32_characters
./mvnw spring-boot:run
```

On Windows PowerShell, set variables with `$env:NAME="value"` and run `.\mvnw.cmd spring-boot:run`.

The backend runs at `http://localhost:8080`.

### 3. Start the frontend

In a second terminal, from the repository root:

```bash
cd vanguardhr-frontend
cp .env.example .env
npm install
npm run dev
```

The frontend runs at `http://localhost:5173`. Locally, you can sign in with the seeded demo account `admin` / `admin123`, or `helix` / `helix123` for a separate organization.

### Running tests

```bash
cd vanguard-hr
./mvnw test
```

Set `GEMINI_API_KEY` and `JWT_SECRET` first, as above.

---

## Deployment

| Component | Platform |
|---|---|
| Frontend | Vercel |
| Backend | Render |
| PostgreSQL | Neon |

**Live frontend:** https://vanguard-hr-f25u.vercel.app

**Backend service:** https://vanguardhr.onrender.com

The Docker image runs with the `prod` profile, which needs these environment variables:

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `GEMINI_API_KEY` | AI features |
| `JWT_SECRET` | Token signing (at least 32 characters) |
| `FRONTEND_URL` | Allowed frontend origin |

The frontend needs `VITE_API_BASE_URL` set to the backend URL ending in `/api`. Secrets are not stored in the repository.

---

## Engineering Highlights

Some of the engineering concepts implemented in this project include:

- Multi-tenant application design and tenant-aware persistence.
- JWT authentication and request security.
- Asynchronous task execution.
- Resume ingestion and text extraction.
- Weighted candidate matching.
- AI integration and background processing.
- Real-time notification delivery.
- Prompt-injection and hidden-text detection for resume uploads.
- Automated testing of tenant isolation and application behavior.

---

## Future Improvements

- Advanced recruiter collaboration.
- More detailed recruitment reporting.
- Expanded candidate communication workflows.
- Improved AI evaluation explainability.
- Additional automated integration tests.

---

## Author

**Gauri Kansal**

B.Tech Computer Science & Engineering

- GitHub: https://github.com/GauriKansal6533
- LinkedIn: https://www.linkedin.com/in/gaurikansal6533
- LeetCode: https://leetcode.com/u/GauriKansal6533

---

<p align="center">
  <strong>VanguardHR — Making recruitment workflows more intelligent and organized.</strong>
</p>
