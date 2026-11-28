package com.jobhub.jobportal.service;

import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.Application;
import com.jobhub.jobportal.model.ApplicationStatus;
import com.jobhub.jobportal.model.Job;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.ApplicationRepository;
import com.jobhub.jobportal.repository.JobRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final JobRepository jobRepository;

    public ApplicationService(ApplicationRepository applicationRepository, JobRepository jobRepository) {
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
    }

    @Transactional
    public Application apply(User user, int jobId) {
        if (!UserService.JOBSEEKER.equalsIgnoreCase(user.getRole())) {
            throw ApiException.forbidden("Only job seekers can apply for jobs.");
        }
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> ApiException.notFound("Job not found."));
        if (applicationRepository.existsByJob_JobIdAndApplicant_UserId(jobId, user.getUserId())) {
            throw ApiException.conflict("You have already applied for this job.");
        }
        try {
            return applicationRepository.saveAndFlush(
                    new Application(job, user, ApplicationStatus.APPLIED.getLabel()));
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("You have already applied for this job.");
        }
    }

    @Transactional(readOnly = true)
    public List<Application> getMyApplications(User requester, int userId) {
        if (requester.getUserId() != userId) {
            throw ApiException.forbidden("You can only view your own applications.");
        }
        return applicationRepository.findByApplicant_UserIdOrderByApplicationIdDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<Application> getApplicantsForJob(User recruiter, int jobId) {
        requireRecruiter(recruiter);
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> ApiException.notFound("Job not found."));
        requireOwner(recruiter, job);
        return applicationRepository.findByJob_JobIdOrderByApplicationIdDesc(jobId);
    }

    @Transactional(readOnly = true)
    public List<Application> getApplicantsForRecruiter(User recruiter) {
        requireRecruiter(recruiter);
        return applicationRepository.findByJob_Recruiter_UserIdOrderByApplicationIdDesc(recruiter.getUserId());
    }

    @Transactional
    public Application updateStatus(User recruiter, int applicationId, String status) {
        requireRecruiter(recruiter);
        ApplicationStatus newStatus = ApplicationStatus.fromLabel(status)
                .orElseThrow(() -> ApiException.badRequest(
                        "Status must be one of: Applied, Shortlisted, Rejected."));
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Application not found."));
        requireOwner(recruiter, application.getJob());
        application.setStatus(newStatus.getLabel());
        return applicationRepository.save(application);
    }

    private static void requireRecruiter(User user) {
        if (!UserService.RECRUITER.equalsIgnoreCase(user.getRole())) {
            throw ApiException.forbidden("This action is only available to recruiter accounts.");
        }
    }

    private static void requireOwner(User recruiter, Job job) {
        if (job.getRecruiter() == null || job.getRecruiter().getUserId() != recruiter.getUserId()) {
            throw ApiException.forbidden("You can only manage applications for jobs you posted.");
        }
    }
}
