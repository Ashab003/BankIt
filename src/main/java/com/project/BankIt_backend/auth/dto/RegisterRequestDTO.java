package com.project.BankIt_backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequestDTO {
    @NotBlank(message = "Full name is required")
    @Size(max = 100, message = "Full name can be at most 100 characters")
    private String fullName;

    @NotBlank(message = "Username is required")
    @Size(max = 50, message = "Username can be at most 50 characters")
    @Pattern(regexp = "[^@]*", message = "Username cannot contain @") //so nobody can use someone else's email as username
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Please provide a valid email format")
    @Size(max = 100, message = "Email can be at most 100 characters")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters long")
    private String password;
}
