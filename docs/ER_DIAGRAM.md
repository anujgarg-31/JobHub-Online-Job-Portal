# JobHub – ER Diagram

Database: `online_job_portal` (MySQL). Source of truth: [`database/online_job_portal.sql`](../database/online_job_portal.sql).

```mermaid
erDiagram
    USER ||--o{ JOB : "posts (recruiter)"
    USER ||--o{ APPLICATION : "submits (job seeker)"
    JOB  ||--o{ APPLICATION : "receives"

    USER {
        int      user_id PK
        string   name
        string   email UK
        string   password "BCrypt hash"
        string   role "jobseeker | recruiter"
        datetime created_at
    }
    JOB {
        int      job_id PK
        string   title
        string   company
        string   location
        string   description
        double   salary
        string   experience
        int      recruiter_id FK "-> user.user_id (nullable, legacy jobs)"
        datetime created_at
    }
    APPLICATION {
        int      application_id PK
        int      job_id FK "-> job.job_id"
        int      user_id FK "-> user.user_id"
        string   status "Applied | Shortlisted | Rejected"
        datetime applied_at
    }
```

## Relationships

| Relationship | Cardinality | Foreign key | Notes |
|---|---|---|---|
| User (recruiter) → Job | 1 : N | `job.recruiter_id` → `user.user_id` | Nullable only for jobs created in Review 1. |
| User (job seeker) → Application | 1 : N | `application.user_id` → `user.user_id` | |
| Job → Application | 1 : N | `application.job_id` → `job.job_id` | |
| User ↔ Job through Application | M : N | – | Application is the link table. |

## Constraints

| Table | Constraint | Purpose |
|---|---|---|
| `user` | `PRIMARY KEY (user_id)` | |
| `user` | `UNIQUE uk_user_email (email)` | No duplicate accounts. |
| `user` | `CHECK role IN ('jobseeker','recruiter')` | Valid roles only. |
| `job` | `FOREIGN KEY fk_job_recruiter` | Job belongs to a recruiter. |
| `job` | `CHECK salary > 0` | |
| `application` | `UNIQUE uk_application_job_user (job_id, user_id)` | One application per user per job. |
| `application` | `FOREIGN KEY fk_application_job`, `fk_application_user` | |
| `application` | `CHECK status IN ('Applied','Shortlisted','Rejected')` | Valid statuses only. |

The `CHECK` constraints need MySQL 8.0.16 or newer (older versions parse but ignore them). The application also enforces every rule in Java, so behaviour does not depend on them.

## Table-name note

The table is called `user` (as in Review 1) so existing data keeps working. `user` is not a reserved word in MySQL; Hibernate quotes it automatically.
