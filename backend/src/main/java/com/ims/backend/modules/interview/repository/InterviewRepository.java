package com.ims.backend.modules.interview.repository;

import com.ims.backend.modules.interview.entity.Interview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface InterviewRepository extends JpaRepository<Interview, Long> {

    List<Interview> findByApplication_Id(Long applicationId);

    Page<Interview> findByStatus(String status, Pageable pageable);

    @Query("""
        SELECT i FROM Interview i
        JOIN i.assignments a
        WHERE a.interviewer.id = :interviewerId
        ORDER BY i.scheduledStartTime DESC
    """)
    Page<Interview> findAssignedInterviews(@Param("interviewerId") Long interviewerId, Pageable pageable);

    @Query("""
        SELECT i FROM Interview i
        WHERE i.application.candidate.user.id = :candidateUserId
        ORDER BY i.scheduledStartTime DESC
    """)
    Page<Interview> findInterviewsForCandidate(@Param("candidateUserId") Long candidateUserId, Pageable pageable);

    // Check if interviewer has a conflicting active interview
    @Query("""
        SELECT COUNT(i) > 0 FROM Interview i
        JOIN i.assignments a
        WHERE a.interviewer.id = :interviewerId
        AND i.status IN ('SCHEDULED', 'CONFIRMED')
        AND (:excludeInterviewId IS NULL OR i.id != :excludeInterviewId)
        AND i.scheduledStartTime < :endTime
        AND i.scheduledEndTime > :startTime
    """)
    boolean hasInterviewerConflict(
        @Param("interviewerId") Long interviewerId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime,
        @Param("excludeInterviewId") Long excludeInterviewId
    );

    // Check if candidate has a conflicting active interview
    @Query("""
        SELECT COUNT(i) > 0 FROM Interview i
        WHERE i.application.candidate.id = :candidateId
        AND i.status IN ('SCHEDULED', 'CONFIRMED')
        AND (:excludeInterviewId IS NULL OR i.id != :excludeInterviewId)
        AND i.scheduledStartTime < :endTime
        AND i.scheduledEndTime > :startTime
    """)
    boolean hasCandidateConflict(
        @Param("candidateId") Long candidateId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime,
        @Param("excludeInterviewId") Long excludeInterviewId
    );
}
