# Infivitt CBT – Backend

The production backend for the Infivitt computer-based-test platform (the `infivitt-cbt` Next.js
frontend). It has the same layout as `hitech-backend`, `SME-ERP`, `Parmeshwari-ERP` and
`keymay-edc-platform-service`: Spring Boot 4.1 on Java 21, a Maven multi-module modular monolith,
OpenAPI-first contracts, Flyway, PostgreSQL and JWT.

## Modules

| Module | What it owns |
|---|---|
| `api-contracts` | The OpenAPI YAML contracts (`src/main/resources/openapi/*.yaml`). The build generates Spring interfaces and DTOs from them, and every controller implements its interface, so a controller that drifts from its contract doesn't compile. |
| `common` | Base entity, error model, exceptions, JSON and paging helpers |
| `user-management-service` | Accounts (ADMIN / TEACHER / STUDENT), sign-in, JWT access tokens, rotating refresh tokens with replay detection, account lockout, per-IP login rate limit, password policy, security config |
| `academic-service` | Institute profile, boards, classes and sections, subjects with chapter/topic syllabus, teachers, students (including bulk import). Adding a teacher or student also creates their sign-in account. |
| `question-bank-service` | The 9 question types (MCQ, MSQ, TRUE_FALSE, FILL_BLANK, NUMERIC, MATCH, ASSERTION, SHORT, LONG), with validation per type, bulk import, search and duplication. Teachers only see the subjects assigned to them. |
| `assessment-service` | Test papers: sections, exam window, duration and exam-hall settings, draft or published. Once a student has started a test, its questions can't be changed. |
| `exam-service` | The exam engine: start/resume, a paper with no answer key in it, autosave, proctoring (tab switches), submit, a server-held deadline with a sweeper that submits abandoned attempts, scoring, results and manual marking |
| `report-service` | Test report (merit list, distribution, section and per-question analysis), CSV export, student analytics, admin and teacher dashboards, results overview |
| `audit-service` | An audit trail of every state-changing request |
| `web-app` | The runnable app: Flyway migrations, global error handling, bootstrap admin, demo seeder, configuration |

Each module depends only on the modules below it. When a lower module needs to ask a higher one
something (for example, academic asking "is this chapter used by questions?"), it defines a port
interface and the higher module implements it. Modules pass read-only snapshot records to each
other, never managed entities.

## How the exam is made fair

- The server owns the clock. The deadline is set when the attempt starts, as `min(start + duration, test end)`. A save that arrives after the deadline plus a short grace period is refused, and the attempt is submitted. A background sweeper (using `FOR UPDATE SKIP LOCKED`, so it is safe to run on more than one instance) submits attempts left open by students who closed the tab.
- The paper a student receives has no correct options, accepted answers, numeric keys or explanations in it. The right-hand column of MATCH questions is always shuffled. Question and option shuffling is computed from the attempt id, so the order is the same after a reload and different from the next student's.
- Scoring happens on the server only. `ScoringEngine` is a line-for-line port of the frontend's `scoring.ts` and is unit-tested. When a question's answer key or marks change, or a test's negative-marking setting changes, every submitted attempt that uses it is re-scored.
- Students can read only their own attempts. Results follow `showResult` / `allowSolutions`. By default, solutions stay hidden until the test window closes (`EXAM_SOLUTIONS_AFTER_WINDOW`).
- Reaching the tab-switch limit submits the attempt. Saves, proctoring events and submit lock the attempt row, so they run one at a time.

## Running locally

```powershell
docker compose up -d postgres
```

```powershell
./mvnw -B install
```

```powershell
$env:DEMO_DATA="true"; $env:BOOTSTRAP_ADMIN_PASSWORD="Admin@1234"; java -jar web-app/target/infivitt-cbt.jar
```

- API: `http://localhost:8080`. Swagger UI: `http://localhost:8080/swagger-ui.html` (it renders the contract YAMLs).
- `DEMO_DATA=true` fills an empty database with a sample school: CBSE Class 10 A/B, Mathematics and Science with syllabus, 2 teachers, 12 students, questions of every type, a live test, a scheduled test and a draft. Demo teachers and students use the password `Demo@1234` (for example `anita.sharma@sunrise.edu.in` and `aarav.patel@student.sunrise.edu.in`). The admin is `admin@infivitt.local`.

All settings are environment variables; see `.env.example`. In production you must set
`JWT_SECRET`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS` and `BOOTSTRAP_ADMIN_PASSWORD`, and leave
`DEMO_DATA` off.

## Production deployment

```powershell
docker compose up -d --build
```

Put it behind nginx or a load balancer that terminates TLS. `server.forward-headers-strategy` is
already set, so client IPs come through correctly. Health checks: `/actuator/health/liveness` and
`/actuator/health/readiness`.

## API conventions

- All endpoints are under `/api/v1`. Send `Authorization: Bearer <accessToken>`. Refresh with `POST /api/v1/auth/refresh`; each refresh returns a new refresh token, and reusing an old one ends that sign-in everywhere.
- Every error response has the same body: `{ "statusCode": 422, "errors": [{ "status": "FAILED", "message": "..." }] }`. The status codes are 400 malformed request, 401 not signed in, 403 not allowed, 404 not found, 409 conflict, 422 broken rule, 423 locked.
- Times are ISO-8601 with an offset and are stored as UTC. Ids are numbers.
- Enum values on the wire match the frontend's values (`"Class Test"`, `"On Leave"`, `"answeredMarked"`, `"correct"`).
