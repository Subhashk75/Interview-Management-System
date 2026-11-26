package com.ims.backend.modules.leave.entity;

import com.ims.backend.common.BaseEntity;
import com.ims.backend.modules.users.entity.Department;
import com.ims.backend.modules.users.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "holidays",
    indexes = {
        @Index(name = "idx_holidays_date", columnList = "holiday_date")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_holiday_date_name", columnNames = {"holiday_date", "name"})
    }
)
public class Holiday extends BaseEntity {

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Builder.Default
    @Column(name = "is_recurring", nullable = false)
    private boolean isRecurring = false;

    @Builder.Default
    @Column(name = "applies_to_all", nullable = false)
    private boolean appliesToAll = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Builder.Default
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "holiday_departments",
        joinColumns = @JoinColumn(name = "holiday_id"),
        inverseJoinColumns = @JoinColumn(name = "department_id")
    )
    private Set<Department> applicableDepartments = new HashSet<>();
}
