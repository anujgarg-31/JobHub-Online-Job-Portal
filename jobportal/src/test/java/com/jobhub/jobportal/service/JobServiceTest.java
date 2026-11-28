package com.jobhub.jobportal.service;

import com.jobhub.jobportal.dto.JobRequest;
import com.jobhub.jobportal.exception.ApiException;
import com.jobhub.jobportal.model.Job;
import com.jobhub.jobportal.model.User;
import com.jobhub.jobportal.repository.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class JobServiceTest {

    @Mock
    JobRepository jobRepository;

    private JobService service;
    private final JobRequest request = new JobRequest(
            " Java Developer ", "ABC Tech", "Noida", "Build APIs", 800000.0, "0-2 years");

    @BeforeEach
    void setUp() {
        service = new JobService(jobRepository);
    }

    private User user(int id, String role) {
        User u = new User("U" + id, "u" + id + "@example.com", "hash", role);
        u.setUserId(id);
        return u;
    }

    @Test
    void create_asRecruiter_savesJobOwnedByRecruiter() {
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));
        User recruiter = user(10, "recruiter");

        Job job = service.create(recruiter, request);

        assertEquals("Java Developer", job.getTitle());
        assertEquals(800000.0, job.getSalary());
        assertEquals(10, job.getRecruiterId());
    }

    @Test
    void create_asJobSeeker_isForbidden() {
        ApiException ex = assertThrows(ApiException.class, () -> service.create(user(1, "jobseeker"), request));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(jobRepository, never()).save(any(Job.class));
    }

    @Test
    void getById_missing_isNotFound() {
        when(jobRepository.findById(404)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> service.getById(404));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void search_trimsInputAndSortsBySalaryDescending() {
        when(jobRepository.search(any(), any(), any(Sort.class))).thenReturn(List.of());

        service.search("  java ", null, "salary_desc");

        ArgumentCaptor<Sort> sort = ArgumentCaptor.forClass(Sort.class);
        verify(jobRepository).search(
                org.mockito.ArgumentMatchers.eq("java"),
                org.mockito.ArgumentMatchers.eq(""),
                sort.capture());
        Sort.Order order = sort.getValue().getOrderFor("salary");
        assertNotNull(order);
        assertEquals(Sort.Direction.DESC, order.getDirection());
    }

    @Test
    void search_invalidSort_isBadRequest() {
        ApiException ex = assertThrows(ApiException.class, () -> service.search("", "", "price"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
}
