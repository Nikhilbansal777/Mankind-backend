package com.mankind.mankindmatrixuserservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import java.time.LocalDate;

public record CreateCorporateAccountRequest(
        @NotBlank String corporateName,
        @NotNull @PastOrPresent LocalDate dateOfJoining
) {
}
