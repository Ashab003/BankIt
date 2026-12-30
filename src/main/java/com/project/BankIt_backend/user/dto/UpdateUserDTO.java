package com.project.BankIt_backend.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

//a field which is missing or empty is not changed
@Data
public class UpdateUserDTO {

    @Size(max = 100, message = "Full name can be at most 100 characters")
    private String fullName;

    @Pattern(regexp = "(\\+?[0-9]{10,15})?", message = "Phone number must be 10 to 15 digits")
    private String phoneNumber;

    @Email(message = "Email is not valid")
    @Size(max = 100, message = "Email can be at most 100 characters")
    private String email;
}
