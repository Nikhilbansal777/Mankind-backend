package com.mankind.mankindmatrixuserservice.service;

import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.mankind.mankindmatrixuserservice.dto.CreateCorporateAccountRequest;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.repository.CorporateAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CorporateAccountService {

    private final CorporateAccountRepository corporateAccountRepository;
    private final UserRepository userRepository;

    public CorporateAccountService(
            CorporateAccountRepository corporateAccountRepository,
            UserRepository userRepository) {
        this.corporateAccountRepository = corporateAccountRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CorporateAccount createCorporateAccount(CreateCorporateAccountRequest request) {
        CorporateAccount account = new CorporateAccount();
        account.setCorporateName(request.corporateName().trim());
        account.setDateOfJoining(request.dateOfJoining());

        return corporateAccountRepository.save(account);
    }

    @Transactional
    public User assignUserToCorporateAccount(Long userId, Long corporateAccountId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        CorporateAccount account = corporateAccountRepository.findById(corporateAccountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Corporate account not found"));

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Administrator accounts cannot be assigned to a corporation");
        }

        user.setCorporateAccount(account);
        user.setRole(Role.CORPORATE);

        return userRepository.save(user);
    }
}
