package com.ims.backend.modules.recruitment.repository;

import com.ims.backend.modules.recruitment.entity.JobApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    boolean existsByJob_IdAndCandidate_Id(Long jobId, Long candidateId);

    Optional<JobApplication> findByJob_IdAndCandidate_Id(Long jobId, Long candidateId);

    Page<JobApplication> findByJob_IdAndDeletedAtIsNull(Long jobId, Pageable pageable);

    Page<JobApplication> findByCandidate_IdAndDeletedAtIsNull(Long candidateId, Pageable pageable);

    Page<JobApplication> findByStatusAndDeletedAtIsNull(String status, Pageable pageable);
}
