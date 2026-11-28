package com.jobhub.jobportal.service;

import com.jobhub.jobportal.dto.JobRequest;
import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.Job;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.JobRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class JobService {

    private final JobRepository jobRepository;

    public JobService(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Transactional
    public Job create(User recruiter, JobRequest request) {
        if (!UserService.RECRUITER.equalsIgnoreCase(recruiter.getRole())) {
            throw ApiException.forbidden("Only recruiters can post jobs.");
        }
        Job job = new Job(
                request.title().trim(),
                request.company().trim(),
                request.location().trim(),
                request.description().trim(),
                request.salary(),
                request.experience().trim());
        job.setRecruiter(recruiter);
        return jobRepository.save(job);
    }

    @Transactional(readOnly = true)
    public List<Job> getAll() {
        return jobRepository.findAll(Sort.by(Sort.Direction.DESC, "jobId"));
    }

    @Transactional(readOnly = true)
    public Job getById(int id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Job not found."));
    }

    /**
     * @param keyword  matches title, company, location or description (blank = any)
     * @param location matches location (blank = any)
     * @param sort     null/blank = newest first, "salary_desc" or "salary_asc"
     */
    @Transactional(readOnly = true)
    public List<Job> search(String keyword, String location, String sort) {
        return jobRepository.search(clean(keyword), clean(location), toSort(sort));
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static Sort toSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "jobId");
        }
        return switch (sort.trim().toLowerCase()) {
            case "salary_desc", "desc" -> Sort.by(Sort.Direction.DESC, "salary");
            case "salary_asc", "asc" -> Sort.by(Sort.Direction.ASC, "salary");
            default -> throw ApiException.badRequest("sort must be salary_desc or salary_asc.");
        };
    }
}
