package com.ims.backend.modules.auth.dto;

import com.ims.backend.modules.users.entity.UserRole;
import com.ims.backend.modules.users.entity.UserStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDto {
    private Long id;
    private String username;
    private String fullName;
    private String email;
    private UserRole role;
    private Long roleId;
    private Long departmentId;
    private String departmentName;
    private String designation;
    private String employmentType;
    private String phone;
    private LocalDate joiningDate;
    private UserStatus status;
    private boolean mustChangePassword;
    private Instant createdAt;
    private Instant updatedAt;
}
