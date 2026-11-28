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

import java.time.LocalDateTime;

/**
 * A job posting. The recruiter who posted it is stored as a foreign key
 * (nullable only so that jobs created before Review 2 keep working).
 */
@Entity
@Table(name = "job")
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "job_id")
    private int jobId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 150)
    private String company;

    @Column(nullable = false, length = 150)
    private String location;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private double salary;

    @Column(length = 100)
    private String experience;

    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "recruiter_id", foreignKey = @ForeignKey(name = "fk_job_recruiter"))
    private User recruiter;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public Job() {
    }

    public Job(String title, String company, String location,
               String description, double salary, String experience) {
        this.title = title;
        this.company = company;
        this.location = location;
        this.description = description;
        this.salary = salary;
        this.experience = experience;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public int getJobId() {
        return jobId;
    }

    public void setJobId(int jobId) {
        this.jobId = jobId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getSalary() {
        return salary;
    }

    public void setSalary(double salary) {
        this.salary = salary;
    }

    public String getExperience() {
        return experience;
    }

    public void setExperience(String experience) {
        this.experience = experience;
    }

    @JsonIgnore
    public User getRecruiter() {
        return recruiter;
    }

    @JsonIgnore
    public void setRecruiter(User recruiter) {
        this.recruiter = recruiter;
    }

    /** Exposed to the frontend instead of the whole recruiter object. */
    @JsonProperty("recruiterId")
    public Integer getRecruiterId() {
        return recruiter == null ? null : recruiter.getUserId();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
