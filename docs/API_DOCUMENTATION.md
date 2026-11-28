# JobHub – API Documentation

Base URL: `http://localhost:8080`  ·  Format: JSON  ·  All endpoints live under `/api`.

## Authentication (lightweight, not JWT)

1. `POST /api/users/login` returns the user's fields plus an opaque random **`token`**.
2. The browser stores it in `localStorage` (`loggedInUser`) and sends it on later requests:
   `Authorization: Bearer <token>`
3. The server looks the token up, finds the user and enforces **roles** (`jobseeker`, `recruiter`) and **ownership** (a recruiter can only manage applications for jobs they posted).

The client **cannot** choose which user it acts as: any `userId` sent in a request body (for example when applying) is ignored.

**Security limitations (please read):**

- Tokens are kept in server memory. Restarting the server logs everyone out, and it does not work across several server instances.
- The token sits in browser `localStorage`, so a cross-site-scripting bug would expose it. The frontend escapes all rendered data to reduce that risk.
- Over plain HTTP the token and password travel unencrypted. Use HTTPS in any real deployment.
- No rate limiting, account lockout, email verification or password reset.
- Tokens expire after `jobhub.auth.token-ttl-minutes` (default 480 = 8 hours).

This is suitable for a college project demo, not for production.

## Error format

Every error uses the same body:

```json
{
  "timestamp": "2026-11-27T16:45:10.123",
  "status": 409,
  "error": "Conflict",
  "message": "You have already applied for this job.",
  "path": "/api/applications",
  "errors": null
}
```

`errors` is filled only for validation failures (400), e.g. `{ "email": "Please enter a valid email address." }`.

| Status | When |
|---|---|
| 200 / 201 / 204 | Success / created / success with no body |
| 400 | Validation failed, malformed JSON, invalid parameter or status value |
| 401 | Missing, invalid or expired token; wrong email/password |
| 403 | Logged in but not allowed (wrong role, not the owner, other user's data) |
| 404 | Job, user, application or URL not found |
| 409 | Duplicate email or duplicate application |
| 500 | Unexpected server error (generic message, details only in the server log) |

## Roles and access

| Endpoint | Public | Job seeker | Recruiter |
|---|:-:|:-:|:-:|
| Register, login | ✔ | | |
| Browse / search / sort / view jobs | ✔ | ✔ | ✔ |
| Post job | | ✘ | ✔ |
| Apply for a job | | ✔ | ✘ |
| My applications | | ✔ (own) | ✘ |
| Applicants of a job / all my applicants | | ✘ | ✔ (own jobs) |
| Update application status | | ✘ | ✔ (own jobs) |
| View a user profile | | own only | own + applicants of own jobs |

---

## Users

### POST `/api/users/register` → 201
Request
```json
{ "name": "Asha Verma", "email": "asha@example.com", "password": "secret1", "role": "jobseeker" }
```
Rules: name required (≤100); valid email (≤150, stored lowercase, must be unique); password 6–72 characters; role `jobseeker` or `recruiter`.
Response (password never included)
```json
{ "userId": 1, "name": "Asha Verma", "email": "asha@example.com", "role": "jobseeker", "createdAt": "2026-11-27T16:45:10.123" }
```
Errors: 400 validation, 409 email already registered.

### POST `/api/users/login` → 200
Request: `{ "email": "asha@example.com", "password": "secret1", "role": "jobseeker" }` (`role` optional; if sent it must match the account).
Response
```json
{ "userId": 1, "name": "Asha Verma", "email": "asha@example.com", "role": "jobseeker", "token": "k3J…" }
```
Errors: 400 missing fields, 401 wrong email or password, 403 role does not match the account.

### POST `/api/users/logout` → 204
Header: `Authorization`. Invalidates the token.

### GET `/api/users/me` → 200
Header: `Authorization`. Returns the logged-in user's profile (same shape as register response).

### GET `/api/users/{id}` → 200
Header: `Authorization`. Allowed for your own id, or (recruiter) for an applicant to one of your jobs. 403 otherwise, 404 if unknown.

---

## Jobs

Job JSON:
```json
{ "jobId": 5, "title": "Java Developer", "company": "ABC Technologies", "location": "Noida",
  "description": "Build APIs", "salary": 650000.0, "experience": "0-2 years",
  "recruiterId": 2, "createdAt": "2026-11-27T16:50:00" }
```

### GET `/api/jobs` → 200 (public)
All jobs, newest first.

### GET `/api/jobs/{id}` → 200 (public)
404 `Job not found.` if missing; 400 if `id` is not a number.

### POST `/api/jobs` → 201 (recruiter)
Header: `Authorization`. Request
```json
{ "title": "Java Developer", "company": "ABC Technologies", "location": "Noida",
  "description": "Build APIs", "salary": 650000, "experience": "0-2 years" }
```
All fields required; `salary` must be > 0. The job is linked to the logged-in recruiter.
Errors: 400, 401, 403 (job seeker).

### GET `/api/jobs/search` → 200 (public)
Query parameters (all optional):

| Parameter | Meaning |
|---|---|
| `keyword` | Case-insensitive match in title, company, location or description |
| `location` | Case-insensitive match in location |
| `sort` | `salary_desc` or `salary_asc` (default: newest first) |

Example: `/api/jobs/search?keyword=java&location=noida`

### GET `/api/jobs/sort-by-salary` → 200 (public)
Highest salary first. `?order=asc` gives lowest first. Accepts the same optional `keyword` and `location` filters.

---

## Applications

Application JSON (the first four fields are the original ones):
```json
{ "applicationId": 9, "jobId": 5, "userId": 1, "status": "Applied",
  "appliedAt": "2026-11-27T17:00:00",
  "jobTitle": "Java Developer", "company": "ABC Technologies", "location": "Noida",
  "salary": 650000.0, "experience": "0-2 years",
  "applicantName": "Asha Verma", "applicantEmail": "asha@example.com" }
```
Allowed `status` values: **Applied**, **Shortlisted**, **Rejected**.

All endpoints below need `Authorization: Bearer <token>`.

### POST `/api/applications` → 201 (job seeker)
Request: `{ "jobId": 5 }`. Status starts as `Applied`.
Errors: 400 missing jobId, 401, 403 (recruiter), 404 unknown job, 409 `You have already applied for this job.`

### GET `/api/applications/user/{userId}` → 200 (job seeker)
Own applications, newest first. 403 if `userId` is not the logged-in user.

### GET `/api/applications/job/{jobId}` → 200 (recruiter)
Applicants for one job. 403 if the job was posted by someone else or the caller is a job seeker; 404 unknown job.

### GET `/api/applications/recruiter` → 200 (recruiter)
All applications for every job the logged-in recruiter posted (used by the Applicants page).

### PUT `/api/applications/{id}/status?status=Shortlisted` → 200 (recruiter)
Returns the updated application. `status` is case-insensitive and stored as `Applied`, `Shortlisted` or `Rejected`.
Errors: 400 invalid status, 401, 403 (not the job owner / job seeker), 404 unknown application.

---

## CORS

Browsers may call `/api/**` from the origins in `jobhub.cors.allowed-origins` (default: `localhost`/`127.0.0.1` on ports 5500, 3000, 8080). Allowed headers: `Authorization`, `Content-Type`. Change it with the `CORS_ALLOWED_ORIGINS` environment variable.

## Compatibility with Review 1

| Review 1 | Review 2 |
|---|---|
| Same URLs and JSON field names (`userId`, `jobId`, `applicationId`, `status`, `title`, …) | unchanged |
| `POST /api/users/login` returned the user | returns the user fields **plus** `token`; no password |
| `POST /api/applications` took `{jobId, userId}` | takes `{jobId}`; `userId` is ignored |
| Endpoints open to anyone | protected as in the table above |
