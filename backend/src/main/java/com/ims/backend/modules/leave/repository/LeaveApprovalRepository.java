package com.ims.backend.modules.leave.repository;

import com.ims.backend.modules.leave.entity.LeaveApproval;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LeaveApprovalRepository extends JpaRepository<LeaveApproval, Long> {
    List<LeaveApproval> findByLeaveApplication_IdOrderByStepNumberAsc(Long leaveApplicationId);
}
