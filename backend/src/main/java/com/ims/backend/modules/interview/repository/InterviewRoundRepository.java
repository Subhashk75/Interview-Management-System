package com.ims.backend.modules.interview.repository;

import com.ims.backend.modules.interview.entity.InterviewRound;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewRoundRepository extends JpaRepository<InterviewRound, Long> {
    List<InterviewRound> findByJob_IdOrderByRoundOrderAsc(Long jobId);
    Optional<InterviewRound> findByJob_IdAndRoundOrder(Long jobId, Integer roundOrder);
}
