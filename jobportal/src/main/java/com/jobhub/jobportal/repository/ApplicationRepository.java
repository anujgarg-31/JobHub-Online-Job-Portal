package com.jobhub.jobportal.repository;

import com.jobhub.jobportal.model.Application;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Integer> {

    boolean existsByJob_JobIdAndApplicant_UserId(int jobId, int userId);

    List<Application> findByApplicant_UserIdOrderByApplicationIdDesc(int userId);

    List<Application> findByJob_JobIdOrderByApplicationIdDesc(int jobId);

    List<Application> findByJob_Recruiter_UserIdOrderByApplicationIdDesc(int recruiterId);

    boolean existsByJob_Recruiter_UserIdAndApplicant_UserId(int recruiterId, int userId);
}
