package com.ims.backend.modules.recruitment.repository;

import com.ims.backend.modules.recruitment.entity.JobPosting;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobPostingRepository extends JpaRepository<JobPosting, Long>, JpaSpecificationExecutor<JobPosting> {

    Page<JobPosting> findByStatusAndDeletedAtIsNull(String status, Pageable pageable);

    @Query("""
        SELECT j FROM JobPosting j
        WHERE j.deletedAt IS NULL
        AND (:status IS NULL OR j.status = :status)
        AND (:departmentId IS NULL OR j.department.id = :departmentId)
        AND (:search IS NULL OR LOWER(j.title) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(j.location) LIKE LOWER(CONCAT('%', :search, '%')))
    """)
    Page<JobPosting> searchJobs(
        @Param("status") String status,
        @Param("departmentId") Long departmentId,
        @Param("search") String search,
        Pageable pageable
    );

    Optional<JobPosting> findByIdAndDeletedAtIsNull(Long id);
}
