package com.ims.backend.modules.interview.repository;

import com.ims.backend.modules.interview.entity.InterviewFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewFeedbackRepository extends JpaRepository<InterviewFeedback, Long> {
    List<InterviewFeedback> findByInterview_Id(Long interviewId);
    Optional<InterviewFeedback> findByInterview_IdAndInterviewer_Id(Long interviewId, Long interviewerId);
    boolean existsByInterview_IdAndInterviewer_Id(Long interviewId, Long interviewerId);
}
