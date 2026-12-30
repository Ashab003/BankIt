package com.project.BankIt_backend.beneficiary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class BeneficiaryAddRequestDTO {

    @NotBlank(message = "Account number is required")
    private String accountNumber;

    @Size(max = 100, message = "Nickname can be at most 100 characters")
    private String nickName; //optional

}