package com.mankind.mankindmatrixuserservice.dto;

import java.time.LocalDate;

public record CorporateAccountResponse(
        Long id,
        String corporateName,
        LocalDate dateOfJoining
) {
}
