package com.jobhub.jobportal.repository;

import com.jobhub.jobportal.model.Job;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JobRepository extends JpaRepository<Job, Integer> {

    /**
     * Case-insensitive search. Pass "" (not null) for a criterion to ignore it.
     * keyword matches title, company, location or description; location matches location.
     */
    @Query("select j from Job j where "
            + "(lower(j.title) like lower(concat('%', :keyword, '%')) "
            + " or lower(j.company) like lower(concat('%', :keyword, '%')) "
            + " or lower(j.location) like lower(concat('%', :keyword, '%')) "
            + " or lower(j.description) like lower(concat('%', :keyword, '%'))) "
            + "and lower(j.location) like lower(concat('%', :location, '%'))")
    List<Job> search(@Param("keyword") String keyword,
                     @Param("location") String location,
                     Sort sort);
}
