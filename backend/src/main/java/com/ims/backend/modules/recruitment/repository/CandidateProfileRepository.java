package com.ims.backend.modules.recruitment.repository;

import com.ims.backend.modules.recruitment.entity.CandidateProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CandidateProfileRepository extends JpaRepository<CandidateProfile, Long> {
    Optional<CandidateProfile> findByEmail(String email);
    Optional<CandidateProfile> findByUser_Id(Long userId);
    boolean existsByEmail(String email);
}
