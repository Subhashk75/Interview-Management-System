package com.ims.backend.modules.leave.repository;

import com.ims.backend.modules.leave.entity.LeaveApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface LeaveApplicationRepository extends JpaRepository<LeaveApplication, Long> {

    Page<LeaveApplication> findByUser_Id(Long userId, Pageable pageable);

    Page<LeaveApplication> findByStatus(String status, Pageable pageable);

    @Query("""
        SELECT COUNT(l) > 0 FROM LeaveApplication l
        WHERE l.user.id = :userId
        AND l.status IN ('PENDING', 'APPROVED')
        AND (:excludeId IS NULL OR l.id != :excludeId)
        AND l.startDate <= :endDate
        AND l.endDate >= :startDate
    """)
    boolean hasOverlappingLeave(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        @Param("excludeId") Long excludeId
    );

    @Query("""
        SELECT COUNT(l) > 0 FROM LeaveApplication l
        WHERE l.user.id = :userId
        AND l.status = 'APPROVED'
        AND :checkDate BETWEEN l.startDate AND l.endDate
    """)
    boolean isUserOnApprovedLeaveOnDate(@Param("userId") Long userId, @Param("checkDate") LocalDate checkDate);
}
