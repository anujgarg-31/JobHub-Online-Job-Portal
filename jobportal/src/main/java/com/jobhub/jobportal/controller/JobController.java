package com.jobhub.jobportal.controller;

import com.jobhub.jobportal.dto.JobRequest;
import com.jobhub.jobportal.model.Job;
import com.jobhub.jobportal.service.AuthService;
import com.jobhub.jobportal.service.JobService;
import com.jobhub.jobportal.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobService;
    private final AuthService authService;

    public JobController(JobService jobService, AuthService authService) {
        this.jobService = jobService;
        this.authService = authService;
    }

    // Public: anyone can browse jobs.
    @GetMapping
    public List<Job> getAllJobs() {
        return jobService.getAll();
    }

    // Recruiters only.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Job addJob(@Valid @RequestBody JobRequest request,
                      @RequestHeader(value = "Authorization", required = false) String authorization) {
        return jobService.create(authService.requireRole(authorization, UserService.RECRUITER), request);
    }

    // The two fixed paths below are matched before "/{id}".
    @GetMapping("/search")
    public List<Job> searchJobs(@RequestParam(required = false) String keyword,
                                @RequestParam(required = false) String location,
                                @RequestParam(required = false) String sort) {
        return jobService.search(keyword, location, sort);
    }

    /** Highest salary first by default; add ?order=asc for lowest first. keyword/location are optional filters. */
    @GetMapping("/sort-by-salary")
    public List<Job> sortJobsBySalary(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String location,
                                      @RequestParam(defaultValue = "desc") String order) {
        return jobService.search(keyword, location, "asc".equalsIgnoreCase(order) ? "salary_asc" : "salary_desc");
    }

    @GetMapping("/{id}")
    public Job getJobById(@PathVariable int id) {
        return jobService.getById(id);
    }
}
