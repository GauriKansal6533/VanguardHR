# VanguardHR

An AI-powered, multi-tenant recruitment management platform built with React and Spring Boot.

## Tech Stack

- **Frontend:** React 19, Vite, JavaScript, CSS
- **Backend:** Java 21, Spring Boot, Spring Security
- **Authentication:** JWT
- **AI:** Google Gemini API
- **Communication:** REST APIs, WebSockets, Server-Sent Events
- **Database:** H2 (current development configuration)

## Features

- Organization registration and authentication
- Multi-tenant data isolation
- Candidate and job profile management
- Resume upload and PDF processing
- Bulk resume import using ZIP files
- Resume-job matching and skill coverage analysis
- AI-generated interview questions and resume insights
- Candidate search and comparison
- Recruitment Kanban pipeline
- Blind recruitment mode
- Hiring analytics dashboard
- Notifications and activity tracking
- Interview scorecards

## Project Structure

```text
VanguardHR/
├── vanguard-hr/
├── vanguardhr-frontend/
└── README.md
```

## Run Locally

### Requirements
- Java 21
- Maven
- Node.js and npm

### Backend

Set `JWT_SECRET` and `GEMINI_API_KEY` as environment variables.

```powershell
cd vanguard-hr
mvn spring-boot:run
```

### Frontend

```powershell
cd vanguardhr-frontend
npm ci
npm run dev
```

## Production Readiness

The application currently runs locally. Production database configuration, deployment setup, and additional integration testing remain to be completed.

## Author

Gauri Kansal