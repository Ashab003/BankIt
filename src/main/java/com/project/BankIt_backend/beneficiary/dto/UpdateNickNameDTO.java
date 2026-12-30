package com.project.BankIt_backend.beneficiary.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

//an empty nickname removes it
@Data
public class UpdateNickNameDTO {

    @Size(max = 100, message = "Nickname can be at most 100 characters")
    private String nickName;
}
