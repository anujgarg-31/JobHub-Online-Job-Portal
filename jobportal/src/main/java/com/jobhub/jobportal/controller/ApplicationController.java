package com.jobhub.jobportal.controller;

import com.jobhub.jobportal.dto.ApplyRequest;
import com.jobhub.jobportal.model.Application;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.service.ApplicationService;
import com.jobhub.jobportal.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Every endpoint here requires a logged-in user; role and ownership checks are in the service. */
@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;
    private final AuthService authService;

    public ApplicationController(ApplicationService applicationService, AuthService authService) {
        this.applicationService = applicationService;
        this.authService = authService;
    }

    // Job seeker applies for a job.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Application applyForJob(@Valid @RequestBody ApplyRequest request,
                                   @RequestHeader(value = "Authorization", required = false) String authorization) {
        User user = authService.requireUser(authorization);
        return applicationService.apply(user, request.jobId());
    }

    // Job seeker: own applications (path userId must be the logged-in user).
    @GetMapping("/user/{userId}")
    public List<Application> getUserApplications(
            @PathVariable int userId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return applicationService.getMyApplications(authService.requireUser(authorization), userId);
    }

    // Recruiter: applicants of one of their own jobs.
    @GetMapping("/job/{jobId}")
    public List<Application> getJobApplications(
            @PathVariable int jobId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return applicationService.getApplicantsForJob(authService.requireUser(authorization), jobId);
    }

    // Recruiter: applicants of all of their jobs.
    @GetMapping("/recruiter")
    public List<Application> getRecruiterApplications(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return applicationService.getApplicantsForRecruiter(authService.requireUser(authorization));
    }

    // Recruiter: change status to Applied, Shortlisted or Rejected.
    @PutMapping("/{id}/status")
    public Application updateStatus(
            @PathVariable int id,
            @RequestParam String status,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return applicationService.updateStatus(authService.requireUser(authorization), id, status);
    }
}
