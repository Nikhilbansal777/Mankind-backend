package com.mankind.mankindmatrixuserservice.controller;

import com.mankind.mankindmatrixuserservice.dto.CorporateAccountResponse;
import com.mankind.mankindmatrixuserservice.dto.CreateCorporateAccountRequest;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.service.CorporateAccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/corporate-accounts")
public class CorporateAccountController {

    private final CorporateAccountService corporateAccountService;

    public CorporateAccountController(CorporateAccountService corporateAccountService) {
        this.corporateAccountService = corporateAccountService;
    }

    @PostMapping
    @PreAuthorize("@userContextService.isAdmin()")
    public ResponseEntity<CorporateAccountResponse> createCorporateAccount(
            @Valid @RequestBody CreateCorporateAccountRequest request) {

        CorporateAccount account = corporateAccountService.createCorporateAccount(request);

        CorporateAccountResponse response = new CorporateAccountResponse(
                account.getId(),
                account.getCorporateName(),
                account.getDateOfJoining()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{corporateAccountId}/users/{userId}")
    @PreAuthorize("@userContextService.isAdmin()")
    public ResponseEntity<java.util.Map<String, Object>> assignUserToCorporateAccount(
            @PathVariable Long corporateAccountId,
            @PathVariable Long userId) {

        User user = corporateAccountService.assignUserToCorporateAccount(
                userId, corporateAccountId);

        return ResponseEntity.ok(java.util.Map.of(
                "userId", user.getId(),
                "corporateAccountId", user.getCorporateAccount().getId(),
                "role", user.getRole().name()
        ));
    }
}
