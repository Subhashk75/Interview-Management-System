package com.ims.backend.modules.users.repository;

import com.ims.backend.modules.users.entity.UserApproval;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserApprovalRepository extends JpaRepository<UserApproval, Long> {
    Optional<UserApproval> findByUser_Id(Long userId);
    Page<UserApproval> findByStatus(String status, Pageable pageable);
}
