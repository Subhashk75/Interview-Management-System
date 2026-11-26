package com.ims.backend.modules.users.repository;

import com.ims.backend.modules.users.entity.WorkingSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkingScheduleRepository extends JpaRepository<WorkingSchedule, Long> {
    List<WorkingSchedule> findByUser_Id(Long userId);
    Optional<WorkingSchedule> findByUser_IdAndDayOfWeek(Long userId, Integer dayOfWeek);
}
