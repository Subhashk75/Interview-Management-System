package com.ims.backend.modules.leave.repository;

import com.ims.backend.modules.leave.entity.Holiday;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface HolidayRepository extends JpaRepository<Holiday, Long> {

    List<Holiday> findByHolidayDateBetween(LocalDate startDate, LocalDate endDate);

    @Query("""
        SELECT h FROM Holiday h
        LEFT JOIN h.applicableDepartments d
        WHERE h.holidayDate = :date
        AND (h.appliesToAll = true OR d.id = :departmentId)
    """)
    List<Holiday> findHolidaysOnDateForDepartment(@Param("date") LocalDate date, @Param("departmentId") Long departmentId);

    @Query("""
        SELECT COUNT(h) > 0 FROM Holiday h
        LEFT JOIN h.applicableDepartments d
        WHERE h.holidayDate = :date
        AND (h.appliesToAll = true OR (:departmentId IS NOT NULL AND d.id = :departmentId))
    """)
    boolean isDateHoliday(@Param("date") LocalDate date, @Param("departmentId") Long departmentId);
}
