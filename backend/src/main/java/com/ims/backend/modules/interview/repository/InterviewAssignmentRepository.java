package com.ims.backend.modules.interview.repository;

import com.ims.backend.modules.interview.entity.InterviewAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewAssignmentRepository extends JpaRepository<InterviewAssignment, Long> {
    List<InterviewAssignment> findByInterview_Id(Long interviewId);
    Optional<InterviewAssignment> findByInterview_IdAndInterviewer_Id(Long interviewId, Long interviewerId);
    boolean existsByInterview_IdAndInterviewer_Id(Long interviewId, Long interviewerId);
}
