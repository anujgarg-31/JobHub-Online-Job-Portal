package com.jobhub.jobportal.service;

import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.Application;
import com.jobhub.jobportal.model.Job;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.ApplicationRepository;
import com.jobhub.jobportal.repository.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApplicationServiceTest {

    @Mock
    ApplicationRepository applicationRepository;
    @Mock
    JobRepository jobRepository;

    private ApplicationService service;
    private User seeker;
    private User recruiter;
    private User otherRecruiter;
    private Job job;

    @BeforeEach
    void setUp() {
        service = new ApplicationService(applicationRepository, jobRepository);
        seeker = user(1, "jobseeker");
        recruiter = user(10, "recruiter");
        otherRecruiter = user(11, "recruiter");
        job = new Job("Java Developer", "ABC", "Noida", "desc", 500000, "1 year");
        job.setJobId(100);
        job.setRecruiter(recruiter);
        when(jobRepository.findById(100)).thenReturn(Optional.of(job));
        when(applicationRepository.saveAndFlush(any(Application.class))).thenAnswer(inv -> inv.getArgument(0));
        when(applicationRepository.save(any(Application.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private User user(int id, String role) {
        User u = new User("U" + id, "u" + id + "@example.com", "hash", role);
        u.setUserId(id);
        return u;
    }

    private Application existingApplication() {
        Application a = new Application(job, seeker, "Applied");
        a.setApplicationId(500);
        when(applicationRepository.findById(500)).thenReturn(Optional.of(a));
        return a;
    }

    @Test
    void apply_createsApplicationWithStatusApplied() {
        Application result = service.apply(seeker, 100);

        assertEquals("Applied", result.getStatus());
        assertEquals(100, result.getJobId());
        assertEquals(1, result.getUserId());
    }

    @Test
    void apply_twice_isConflict() {
        when(applicationRepository.existsByJob_JobIdAndApplicant_UserId(100, 1)).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () -> service.apply(seeker, 100));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(applicationRepository, never()).saveAndFlush(any(Application.class));
    }

    @Test
    void apply_asRecruiter_isForbidden() {
        ApiException ex = assertThrows(ApiException.class, () -> service.apply(recruiter, 100));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void apply_unknownJob_isNotFound() {
        when(jobRepository.findById(999)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> service.apply(seeker, 999));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void myApplications_ofAnotherUser_isForbidden() {
        ApiException ex = assertThrows(ApiException.class, () -> service.getMyApplications(seeker, 2));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void applicantsForJob_asJobSeeker_isForbidden() {
        ApiException ex = assertThrows(ApiException.class, () -> service.getApplicantsForJob(seeker, 100));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void applicantsForJob_byAnotherRecruiter_isForbidden() {
        ApiException ex = assertThrows(ApiException.class, () -> service.getApplicantsForJob(otherRecruiter, 100));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void updateStatus_byOwner_changesStatusCaseInsensitively() {
        existingApplication();

        Application updated = service.updateStatus(recruiter, 500, "shortlisted");
        assertEquals("Shortlisted", updated.getStatus());

        updated = service.updateStatus(recruiter, 500, "REJECTED");
        assertEquals("Rejected", updated.getStatus());
    }

    @Test
    void updateStatus_invalidValue_isBadRequest() {
        existingApplication();

        ApiException ex = assertThrows(ApiException.class, () -> service.updateStatus(recruiter, 500, "Hired"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void updateStatus_byOtherRecruiter_isForbidden() {
        existingApplication();

        ApiException ex = assertThrows(ApiException.class, () -> service.updateStatus(otherRecruiter, 500, "Rejected"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void updateStatus_byJobSeeker_isForbidden() {
        existingApplication();

        ApiException ex = assertThrows(ApiException.class, () -> service.updateStatus(seeker, 500, "Rejected"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void updateStatus_unknownApplication_isNotFound() {
        when(applicationRepository.findById(777)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> service.updateStatus(recruiter, 777, "Rejected"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }
}
