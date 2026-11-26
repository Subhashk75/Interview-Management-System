package com.ims.backend.modules.users.dto;

import com.ims.backend.modules.users.entity.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateUserRequest {

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50)
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$")
    @Schema(example = "asmith")
    private String username;

    @NotBlank(message = "Full name is required")
    @Size(max = 150)
    @Schema(example = "Alexandra Smith")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email format")
    @Size(max = 150)
    @Schema(example = "alexandra.smith@acme.com")
    private String email;

    @NotNull(message = "User role is required")
    @Schema(example = "INTERVIEWER")
    private UserRole role;

    @Schema(example = "1")
    private Long departmentId;

    @Schema(example = "Senior Technical Lead")
    private String designation;

    @Builder.Default
    @Schema(example = "FULL_TIME")
    private String employmentType = "FULL_TIME";

    @Schema(example = "+1-555-0199")
    private String phone;

    @Schema(example = "2026-02-01")
    private LocalDate joiningDate;

}
