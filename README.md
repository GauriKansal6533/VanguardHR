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

> Add your actual application screenshots to `docs/assets/` and update the image paths below.

### Dashboard

![VanguardHR Dashboard](docs/assets/dashboard.png)

### Candidate Management

![Candidate Management](docs/assets/candidates.png)

### Candidate Evaluation

![Candidate Evaluation](docs/assets/evaluation.png)

### Recruitment Analytics

![Recruitment Analytics](docs/assets/analytics.png)

### AI Recruitment Assistant

![AI Recruitment Assistant](docs/assets/copilot.png)

---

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
- Text similarity: 60%
- Skill coverage: 40%

### 3. AI-Assisted Recruitment
- Generate interview questions based on candidate evaluations.
- Generate resume insights and summaries.
- Identify candidate strengths and potential risks.
- Process AI tasks asynchronously.

### 4. Recruitment Workflow
- Manage candidate evaluation decisions.
- Track evaluation status.
- Use a Kanban-style recruitment workflow.
- Maintain recruitment activity history.
- Compare candidates.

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
- WebSocket-powered recruitment assistant.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React, Vite, JavaScript |
| Backend | Java 21, Spring Boot |
| Security | Spring Security, JWT |
| Database | PostgreSQL, Hibernate/JPA |
| AI Integration | Google Gemini |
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
    C --> K[WebSocket Assistant]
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
- Maven
- Node.js and npm
- Git
- PostgreSQL if using a PostgreSQL configuration

### 1. Clone the repository

```bash
git clone https://github.com/GauriKansal6533/VanguardHR.git
cd VanguardHR
```

### 2. Start the backend

```bash
cd vanguard-hr
```

Configure the required application properties and environment variables for your local database and AI integration.

Example environment variables:

```env
DB_URL=your_database_jdbc_url
DB_USERNAME=your_database_username
DB_PASSWORD=your_database_password
GEMINI_API_KEY=your_gemini_api_key
JWT_SECRET=your_secure_jwt_secret
```

Run the backend:

```bash
mvn spring-boot:run
```

Backend default local address:

```text
http://localhost:8080
```

### 3. Start the frontend

Open another terminal:

```bash
cd vanguardhr-frontend
npm install
```

Create a `.env` file:

```env
VITE_API_BASE_URL=http://localhost:8080/api
```

Start the development server:

```bash
npm run dev
```

Frontend default local address:

```text
http://localhost:5173
```

---

## Deployment

| Component | Platform |
|---|---|
| Frontend | Vercel |
| Backend | Render |
| PostgreSQL | Neon |

**Live frontend:** https://vanguard-hr-f25u.vercel.app

**Backend service:** https://vanguardhr.onrender.com

Production secrets and database credentials are configured through deployment environment variables and are not stored in the repository.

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
