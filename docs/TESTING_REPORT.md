# JobHub – Testing Report (Review 2)

This report lists what was executed while preparing this submission and what you still need to run yourself (section 5).

## 1. Environment notes

- The Java tests were run with Maven (`mvnw clean test`) and **all 48 passed** (0 failures, 0 errors), as recorded in the generated `target/surefire-reports` (section 4).
- The frontend browser checks (section 2) used a mock API, because the sandbox used for them had no MySQL server. The manual end-to-end checklist (section 5) against real MySQL is run by you on your own machine.

## 2. Checks that were actually executed

| # | Check | How | Result |
|---|---|---|---|
| 1 | `script.js` syntax | `node --check frontend/script.js` | Passed |
| 2 | Java syntax of all main and test sources | `javac -proc:none --release 21` over every `.java` file; errors filtered for anything other than unresolved Spring/JPA/JUnit symbols | No syntax errors. (Unresolved-library errors are expected without Maven dependencies, so this is **not** a full compile.) |
| 3 | Custom imports have source files | Script compared every `import com.jobhub.jobportal.*` with files on disk | None missing |
| 4 | Frontend behaviour in a real browser | Headless Chromium (Playwright) opened the actual pages from `frontend/` against a **mock API written to follow the controllers' endpoints and JSON** | 34 of 34 checks passed (list below) |
| 5 | Home page after the review fixes | Chromium with the jobs API mocked as: 4 jobs, no jobs, request failing | Shows the 3 newest jobs (HTML escaped) / "No jobs have been posted yet" / "Unable to load jobs right now"; no JavaScript errors; category cards link to `jobs.html?keyword=…` |

### Browser checks (against a mock API, not the Spring backend)

Register shows the server's error message (409) and success popup · login error (401) · login stores `{userId,name,email,role,token}` and redirects by role (seeker and recruiter) · job title containing `<img onerror>` is rendered as text and does not run · `&` in company name displayed correctly · search calls `/api/jobs/search?keyword=…&location=…` · sort calls `/api/jobs/sort-by-salary` with the same filters · job details call `/api/jobs/{id}` · apply sends `Authorization: Bearer …` and body `{"jobId":5}` only · home-page search opens `jobs.html?keyword=…&location=…` pre-filled · My Applications renders escaped data · profile refreshes from `/api/users/me` · Applicants page loads `/api/applications/recruiter` and shows the count · status update sends `PUT …/status?status=Shortlisted` with token and updates the page · Post Job sends token and JSON fields · logged-out visitor is redirected to login · job seeker is redirected away from recruiter pages · logout clears storage and calls `/api/users/logout` · no horizontal scrolling at 375 px width on all 10 pages · no uncaught JavaScript errors.

These checks prove the frontend matches the documented contract. They do **not** prove the Spring code behaves the same way; that is what the Java tests are for.

## 3. Automated tests (48 test methods, all passed)

48 test methods in `jobportal/src/test/java/com/jobhub/jobportal/`:

| File | Type | Tests | Covers |
|---|---|---:|---|
| `service/UserServiceTest` | Unit (Mockito) | 13 | BCrypt hashing on register, email/role normalisation, duplicate email → 409, invalid role, login success/failure, role mismatch, legacy plain-text password upgrade (and disabling it), profile access rules |
| `service/AuthServiceTest` | Unit | 7 | Token issue/lookup, uniqueness, missing/malformed header, unknown token, expiry, logout, role check |
| `service/JobServiceTest` | Unit | 5 | Recruiter-only posting, ownership, 404, search trimming, salary sorting, invalid sort |
| `service/ApplicationServiceTest` | Unit | 12 | Apply, duplicate → 409, recruiter cannot apply, unknown job, own-applications rule, applicant visibility, status update (case-insensitive, invalid value, not owner, job seeker, unknown id) |
| `integration/JobPortalApiIntegrationTest` | Full stack (`@SpringBootTest`, MockMvc, H2 in MySQL mode) | 10 | Whole API flow over HTTP: register/login/validation errors, password never in responses and stored as BCrypt, 401/403/404/409 cases, post/search/sort jobs, apply, my applications, applicants, status updates |
| `JobportalApplicationTests` | Context load (H2) | 1 | Spring context and JPA mappings start |

The integration tests use H2 (`src/test/resources/application.properties`), so they need **no MySQL**. They verify the JPA mappings and queries on H2 only; they do not verify MySQL itself or `database/online_job_portal.sql`.

## 4. How to run the tests yourself

```
cd jobportal
.\mvnw.cmd clean test        # Windows
.\mvnw.cmd clean package
./mvnw clean test            # macOS / Linux
```

Results (from the surefire reports; re-run and update the date if you change any Java code):

| Command | Date | Result |
|---|---|---|
| `mvnw clean test` | 27 Nov 2026 | 48 tests run, 0 failures, 0 errors |
| `mvnw clean package` | | Run once before submitting and record here |

## 5. Manual end-to-end checklist (needs MySQL and the running backend)

Run this once on your own machine (MySQL + backend + frontend on port 5500) and note the result.

| # | Step | Expected | Result |
|---|---|---|---|
| 1 | Import `database/online_job_portal.sql` | Tables `user`, `job`, `application` exist | |
| 2 | Start backend | Starts on port 8080 without errors | |
| 3 | Register a job seeker and a recruiter | Success popup; same email again → "already exists" | |
| 4 | Check `SELECT password FROM user;` | Values start with `$2` (BCrypt) | |
| 5 | Login with a wrong password | "Invalid email or password." | |
| 6 | Login as recruiter, post a job | "Job posted successfully" | |
| 7 | Open Jobs page; search, sort | Matching jobs; highest salary first | |
| 8 | Login as job seeker, view details, apply | "Application submitted"; applying again → error message | |
| 9 | My Applications | Shows the job with status Applied | |
| 10 | Recruiter → Applicants, set Shortlisted / Rejected | Status changes; seeker sees it on refresh | |
| 11 | Seeker opens `recruiter-dashboard.html` | Redirected to the seeker dashboard | |
| 12 | Resize browser to phone width | Layout stays usable, no sideways scrolling | |

## 6. Known limitations

- Session tokens are in-memory (lost on restart) and stored in `localStorage` (see `API_DOCUMENTATION.md`).
- The SQL script and the manual checklist above must be run by you against a real MySQL server.
- Hibernate `update` mode cannot add the new unique constraints/foreign keys to an old database whose data violates them (see the upgrade notes in the SQL file).
