# JobHub – Online Job Portal

A full-stack web application where recruiters post jobs and job seekers search, sort and apply for them. Recruiters then review applicants and mark them **Shortlisted** or **Rejected**.

## 1. Introduction

JobHub is a college project (Review 2). The website pages from Review 1 keep their design (the home page now shows real jobs from the backend); Review 2 adds a real backend: validated REST APIs, BCrypt password hashing, role-based access, a proper MySQL schema and automated tests.

## 2. Problem statement

Job seekers often have to search several places to find openings, and recruiters struggle to collect and track applications. JobHub gives both sides one place: seekers find and apply for jobs, recruiters publish jobs and manage the applications they receive.

## 3. Objectives

- Let users register and log in as **Job Seeker** or **Recruiter**.
- Let recruiters post jobs and see who applied.
- Let job seekers browse, search, sort by salary, view details and apply once per job.
- Let recruiters update an application's status.
- Store data safely in MySQL (hashed passwords, constraints, no duplicates).
- Keep the Review 1 look and feel while making the system work end to end.

## 4. Features

| Area | Feature |
|---|---|
| Accounts | Registration, login/logout, duplicate-email prevention, BCrypt hashing, profile page |
| Jobs | Post job (recruiter), list all, view by id, search (title/company/location/description), location filter, sort by salary |
| Applications | Apply (once per job), My Applications, applicants per job, status: Applied / Shortlisted / Rejected |
| Security | Server-side role and ownership checks, input validation, passwords never returned, HTML escaping in the frontend |
| Quality | Consistent JSON errors with correct HTTP codes, CORS configuration, responsive pages, 48 automated test methods |

## 5. Technology stack

Java 21+ · Spring Boot 4.1.1 (Spring MVC, Spring Data JPA/Hibernate) · MySQL 8 · Bean Validation · `spring-security-crypto` (BCrypt only) · HTML, CSS, JavaScript (no framework) · Maven Wrapper · JUnit 5, Mockito, MockMvc, H2 (tests only).

## 6. Architecture

```
Browser (frontend/*.html + script.js)
        │  JSON over HTTP, header  Authorization: Bearer <token>
        ▼
controller   REST endpoints, @Valid request DTOs          (UserController, JobController, ApplicationController)
        ▼
service      business rules, roles, ownership, sessions   (UserService, JobService, ApplicationService, AuthService)
        ▼
repository   Spring Data JPA                              (UserRepository, JobRepository, ApplicationRepository)
        ▼
MySQL        online_job_portal  (user, job, application)

Cross-cutting: GlobalExceptionHandler (uniform errors) · WebConfig (CORS, BCrypt bean)
```

**Identity.** After login the server issues a random opaque token and remembers which user owns it. It is *not* JWT and *not* Spring Security. The server decides who is calling, so a client cannot pretend to be another user by sending a `userId`. Limitations (in-memory tokens, `localStorage`, plain HTTP) are listed in [docs/API_DOCUMENTATION.md](docs/API_DOCUMENTATION.md); this is fine for a college demo but not production-grade.

## 7. Project folder structure

```
JobHub/
├── frontend/                    static website (same design as Review 1)
│   ├── index.html  login.html  register.html  jobs.html
│   ├── jobseeker-dashboard.html  recruiter-dashboard.html
│   ├── profile.html  post-job.html  applicants.html  my-applications.html
│   ├── script.js                all API calls and page logic
│   └── style.css
├── jobportal/                   Spring Boot backend
│   ├── pom.xml  mvnw  mvnw.cmd  .mvn/
│   ├── application-local.properties.example
│   └── src/
│       ├── main/java/com/jobhub/jobportal/
│       │   ├── controller/  service/  repository/  model/
│       │   ├── dto/  exception/  config/
│       │   └── JobportalApplication.java
│       ├── main/resources/application.properties
│       └── test/                unit + integration tests (H2)
├── database/online_job_portal.sql
├── docs/  API_DOCUMENTATION.md  TESTING_REPORT.md  ER_DIAGRAM.md
├── README.md
└── .gitignore
```

## 8. Database design

Database `online_job_portal`, three tables (details and Mermaid diagram in [docs/ER_DIAGRAM.md](docs/ER_DIAGRAM.md)):

| Table | Key columns |
|---|---|
| `user` | `user_id` PK, `name`, `email` UNIQUE, `password` (BCrypt), `role` (jobseeker/recruiter), `created_at` |
| `job` | `job_id` PK, `title`, `company`, `location`, `description`, `salary`, `experience`, `recruiter_id` FK → user, `created_at` |
| `application` | `application_id` PK, `job_id` FK → job, `user_id` FK → user, `status`, `applied_at`, UNIQUE(`job_id`,`user_id`) |

## 9. Prerequisites

- JDK 21 or newer (`java -version`)
- MySQL 8.x server and the `mysql` client (or MySQL Workbench)
- Internet access the first time (Maven downloads dependencies)
- Any static web server for the frontend: VS Code *Live Server*, or Python (`python -m http.server`)

## 10. MySQL setup

1. Start MySQL.
2. Import the schema (creates the database and tables; it never deletes data):
   ```
   mysql -u root -p < database/online_job_portal.sql
   ```
   (Or open the file in MySQL Workbench and run it.)
3. Hibernate is set to `ddl-auto=update`, so it also adds anything missing at start-up. It never drops tables or data.

**Existing Review 1 database?** Keep using it. Read the "upgrading" notes at the bottom of the SQL file. Short version: Review 1 accounts stored plain-text passwords; they still log in once and are converted to BCrypt automatically (`jobhub.auth.legacy-plaintext-upgrade=true`). Old jobs have no recruiter, so assign them with the `UPDATE` shown in the SQL file if a recruiter should manage their applicants.

## 11. Backend setup

The database password is **not** stored in the project. Choose one way to provide it:

**A. Environment variables (Windows PowerShell)**
```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your-mysql-password"
# optional: $env:DB_URL = "jdbc:mysql://localhost:3306/online_job_portal?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
```

**B. Private file** – copy `jobportal/application-local.properties.example` to `jobportal/application-local.properties` and edit the password. This file is git-ignored.

> The Review 1 ZIP contained a real MySQL password in `application.properties`. It has been removed here; consider changing that MySQL password.

## 12. Frontend setup

No build step. Serve the `frontend/` folder on **port 5500** (the backend allows this origin by default):

```
cd frontend
python -m http.server 5500
```
or right-click `index.html` → *Open with Live Server* in VS Code. Do not open the files with `file://`, because the browser blocks those requests.

The API address is `http://localhost:8080` (constant `API_BASE` at the top of `frontend/script.js`). To use another frontend port, set `CORS_ALLOWED_ORIGINS` before starting the backend.

## 13. How to run the project

```powershell
# 1) MySQL running and schema imported (section 10)
# 2) Backend
cd jobportal
.\mvnw.cmd spring-boot:run          # macOS/Linux: ./mvnw spring-boot:run
# 3) Frontend (second terminal)
cd frontend
python -m http.server 5500
# 4) Open http://localhost:5500/index.html
```

Demo walk-through: register a **Recruiter** and a **Job Seeker** → recruiter posts a job → seeker searches, views details and applies → recruiter opens *Applicants* and sets *Shortlisted* or *Rejected* → seeker sees the new status under *My Applications*.

Build a runnable jar: `.\mvnw.cmd clean package` then `java -jar target\jobportal-0.0.1-SNAPSHOT.jar`.

## 14. API endpoints

Full details, request/response examples and error codes: [docs/API_DOCUMENTATION.md](docs/API_DOCUMENTATION.md).

| Method | URL | Who | Purpose |
|---|---|---|---|
| POST | `/api/users/register` | public | Register (201) |
| POST | `/api/users/login` | public | Login, returns user + token |
| POST | `/api/users/logout` | logged in | Invalidate token |
| GET | `/api/users/me` | logged in | Own profile |
| GET | `/api/users/{id}` | self / recruiter of applicant | Get user profile |
| GET | `/api/jobs` | public | All jobs |
| GET | `/api/jobs/{id}` | public | Job by id |
| GET | `/api/jobs/search?keyword=&location=&sort=` | public | Search jobs |
| GET | `/api/jobs/sort-by-salary?order=desc\|asc` | public | Sort by salary |
| POST | `/api/jobs` | recruiter | Post a job (201) |
| POST | `/api/applications` | job seeker | Apply `{ "jobId": 1 }` (201) |
| GET | `/api/applications/user/{userId}` | job seeker (own) | My applications |
| GET | `/api/applications/job/{jobId}` | recruiter (own job) | Applicants for a job |
| GET | `/api/applications/recruiter` | recruiter | Applicants for all my jobs |
| PUT | `/api/applications/{id}/status?status=Shortlisted` | recruiter (own job) | Applied / Shortlisted / Rejected |

## 15. Testing instructions

```
cd jobportal
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```

Tests use an in-memory H2 database, so MySQL is not needed. What each test covers, what was executed while preparing this submission, and a manual end-to-end checklist are in [docs/TESTING_REPORT.md](docs/TESTING_REPORT.md). All 48 tests pass (see the results table in that report).

## Troubleshooting

| Problem | Fix |
|---|---|
| "Cannot connect to the Java backend" | Backend not running, or frontend is not served from an allowed origin (port 5500). |
| `Access denied for user 'root'` | `DB_PASSWORD` / `application-local.properties` not set. |
| `Unknown database` | Run `database/online_job_portal.sql` first. |
| Logged out after restarting the backend | Expected: sessions are in memory. Log in again. |
| Old Review 1 account cannot log in | Set `jobhub.auth.legacy-plaintext-upgrade=true`, or register again with another email. |
