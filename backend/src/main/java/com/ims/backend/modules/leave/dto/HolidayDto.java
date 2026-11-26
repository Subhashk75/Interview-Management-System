package com.ims.backend.modules.leave.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HolidayDto {
    private Long id;
    private String name;
    private LocalDate holidayDate;
    private boolean isRecurring;
    private boolean appliesToAll;
    private Set<String> departmentNames;
}
