package com.ims.backend.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {

    @NotBlank
    @Size(max = 128)
    private String token;

    @NotBlank
    @Size(min = 12, max = 64)
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d]).{12,64}$",
            message = "Password must contain uppercase, lowercase, a number, and a special character"
    )
    private String newPassword;

    @NotBlank
    private String confirmPassword;
}
