package com.jobhub.jobportal.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * A job seeker's application for a job. One user can apply to a job only once.
 * The JSON keeps the original fields (applicationId, jobId, userId, status)
 * and adds read-only convenience fields used by the frontend.
 */
@Entity
@Table(
        name = "application",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_application_job_user", columnNames = {"job_id", "user_id"})
)
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private int applicationId;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "job_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_application_job"))
    private Job job;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_application_user"))
    private User applicant;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "applied_at", updatable = false)
    private LocalDateTime appliedAt;

    public Application() {
    }

    public Application(Job job, User applicant, String status) {
        this.job = job;
        this.applicant = applicant;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        if (appliedAt == null) {
            appliedAt = LocalDateTime.now();
        }
    }

    public int getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(int applicationId) {
        this.applicationId = applicationId;
    }

    @JsonIgnore
    public Job getJob() {
        return job;
    }

    @JsonIgnore
    public void setJob(Job job) {
        this.job = job;
    }

    @JsonIgnore
    public User getApplicant() {
        return applicant;
    }

    @JsonIgnore
    public void setApplicant(User applicant) {
        this.applicant = applicant;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getAppliedAt() {
        return appliedAt;
    }

    // ---- read-only JSON fields (original names kept for the frontend) ----

    @JsonProperty("jobId")
    public int getJobId() {
        return job.getJobId();
    }

    @JsonProperty("userId")
    public int getUserId() {
        return applicant.getUserId();
    }

    @JsonProperty("jobTitle")
    public String getJobTitle() {
        return job.getTitle();
    }

    @JsonProperty("company")
    public String getCompany() {
        return job.getCompany();
    }

    @JsonProperty("location")
    public String getLocation() {
        return job.getLocation();
    }

    @JsonProperty("salary")
    public double getSalary() {
        return job.getSalary();
    }

    @JsonProperty("experience")
    public String getExperience() {
        return job.getExperience();
    }

    @JsonProperty("applicantName")
    public String getApplicantName() {
        return applicant.getName();
    }

    @JsonProperty("applicantEmail")
    public String getApplicantEmail() {
        return applicant.getEmail();
    }
}
