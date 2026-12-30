package com.project.BankIt_backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResetPasswordRequestDTO {

    @NotBlank
    @Email
    private String email;

    @NotBlank @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters long")
    private String newPassword;

    @NotBlank
    private String resetToken;
}
