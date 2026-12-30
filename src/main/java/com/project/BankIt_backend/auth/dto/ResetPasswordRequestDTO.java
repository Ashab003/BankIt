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

    @NotBlank @Size(min = 8)
    private String newPassword;

    @NotBlank
    private String resetToken;
}
