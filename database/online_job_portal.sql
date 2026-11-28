-- =====================================================================
-- JobHub - Online Job Portal : MySQL schema (MySQL 8.0.16+ recommended)
-- Database : online_job_portal
--
-- Safe to run more than once: it only creates what is missing and never
-- drops, truncates or deletes anything.
--
-- The schema matches the JPA entities (User, Job, Application), so Hibernate
-- works with it whether spring.jpa.hibernate.ddl-auto is "update" or "validate".
--
-- Import:   mysql -u root -p < database/online_job_portal.sql
-- =====================================================================

CREATE DATABASE IF NOT EXISTS online_job_portal
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE online_job_portal;

-- ---------------------------------------------------------------------
-- user  (entity User). Table keeps its original name "user".
-- password holds a BCrypt hash (60 characters), never plain text.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    user_id     INT          NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL,
    password    VARCHAR(255) NOT NULL,
    role        VARCHAR(20)  NOT NULL,
    created_at  DATETIME(6)  NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_user_email UNIQUE (email),
    CONSTRAINT chk_user_role CHECK (role IN ('jobseeker', 'recruiter'))
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- job  (entity Job). recruiter_id is the recruiter who posted the job.
-- It may be NULL only for jobs created before Review 2.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS job (
    job_id        INT           NOT NULL AUTO_INCREMENT,
    title         VARCHAR(150)  NOT NULL,
    company       VARCHAR(150)  NOT NULL,
    location      VARCHAR(150)  NOT NULL,
    description   VARCHAR(2000) NULL,
    salary        DOUBLE        NOT NULL,
    experience    VARCHAR(100)  NULL,
    recruiter_id  INT           NULL,
    created_at    DATETIME(6)   NULL,
    PRIMARY KEY (job_id),
    CONSTRAINT fk_job_recruiter FOREIGN KEY (recruiter_id) REFERENCES `user` (user_id),
    CONSTRAINT chk_job_salary CHECK (salary > 0),
    INDEX idx_job_salary (salary),
    INDEX idx_job_location (location)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- application  (entity Application). A user can apply to a job only once.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS application (
    application_id  INT         NOT NULL AUTO_INCREMENT,
    job_id          INT         NOT NULL,
    user_id         INT         NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'Applied',
    applied_at      DATETIME(6) NULL,
    PRIMARY KEY (application_id),
    CONSTRAINT uk_application_job_user UNIQUE (job_id, user_id),
    CONSTRAINT fk_application_job  FOREIGN KEY (job_id)  REFERENCES job (job_id),
    CONSTRAINT fk_application_user FOREIGN KEY (user_id) REFERENCES `user` (user_id),
    CONSTRAINT chk_application_status CHECK (status IN ('Applied', 'Shortlisted', 'Rejected'))
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- OPTIONAL sample jobs (inserted only while the job table is empty).
-- They have no recruiter, so they are visible to everyone but no recruiter can
-- manage their applicants. For a full demo, register a recruiter and a job
-- seeker in the website and post jobs from the recruiter account instead.
-- ---------------------------------------------------------------------
INSERT INTO job (title, company, location, description, salary, experience, created_at)
SELECT * FROM (
    SELECT 'Java Developer' AS title, 'ABC Technologies' AS company, 'Noida' AS location,
           'Build and maintain Spring Boot REST APIs.' AS description,
           650000 AS salary, '0-2 years' AS experience, NOW(6) AS created_at
    UNION ALL
    SELECT 'Python Developer', 'Tech Solutions', 'Delhi',
           'Develop data processing services and automation scripts.',
           550000, '1-3 years', NOW(6)
    UNION ALL
    SELECT 'Frontend Developer', 'WebWorks Pvt Ltd', 'Gurugram',
           'Create responsive user interfaces with HTML, CSS and JavaScript.',
           700000, '1-3 years', NOW(6)
) AS sample_jobs
WHERE (SELECT COUNT(*) FROM job) = 0;

-- =====================================================================
-- UPGRADING A DATABASE CREATED FOR REVIEW 1 (read-only helper queries)
-- =====================================================================
-- 1) Review 1 stored passwords as plain text. List the accounts that have not
--    been converted to BCrypt yet:
--
--      SELECT user_id, email FROM `user` WHERE password NOT LIKE '$2%';
--
--    With jobhub.auth.legacy-plaintext-upgrade=true (default) these accounts keep
--    working: the first successful login replaces the plain-text password by its
--    BCrypt hash. If you turn that option off, those users must register again
--    with a new email, or you can remove the old test accounts yourself.
--
-- 2) Review 1 jobs have no recruiter. To let a recruiter manage applicants of an
--    old job, assign it manually (replace the numbers):
--
--      UPDATE job SET recruiter_id = 2 WHERE job_id = 1;
--
-- 3) With ddl-auto=update, Hibernate adds the missing columns (recruiter_id,
--    created_at, applied_at) automatically. Adding a unique constraint or foreign
--    key fails (with a warning in the log) if old data breaks it, for example two
--    accounts with one email or an application for a deleted job. Fix such rows,
--    then restart.
