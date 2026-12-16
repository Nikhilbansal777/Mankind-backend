package com.mankind.mankindmatrixuserservice.service;

import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.dto.CreateCorporateAccountRequest;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.repository.CorporateAccountRepository;
import com.mankind.mankindmatrixuserservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorporateAccountServiceTest {

    @Mock
    private CorporateAccountRepository corporateAccountRepository;

    @Mock
    private UserRepository userRepository;

    private CorporateAccountService corporateAccountService;

    @BeforeEach
    void setUp() {
        corporateAccountService = new CorporateAccountService(
                corporateAccountRepository, userRepository);
    }

    @Test
    void createCorporateAccount_savesAccount() {
        LocalDate joiningDate = LocalDate.of(2026, 10, 27);
        CreateCorporateAccountRequest request =
                new CreateCorporateAccountRequest(" Acme Corporation ", joiningDate);

        when(corporateAccountRepository.save(any(CorporateAccount.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CorporateAccount result =
                corporateAccountService.createCorporateAccount(request);

        assertEquals("Acme Corporation", result.getCorporateName());
        assertEquals(joiningDate, result.getDateOfJoining());
        verify(corporateAccountRepository).save(result);
    }

    @Test
    void assignUser_successfullyAssociatesCorporateAccount() {
        User user = new User();
        user.setId(20L);
        user.setRole(Role.USER);

        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        when(userRepository.findById(20L)).thenReturn(Optional.of(user));
        when(corporateAccountRepository.findById(10L))
                .thenReturn(Optional.of(account));
        when(userRepository.save(user)).thenReturn(user);

        User result =
                corporateAccountService.assignUserToCorporateAccount(20L, 10L);

        assertSame(account, result.getCorporateAccount());
        assertEquals(Role.CORPORATE, result.getRole());
        verify(userRepository).save(user);
    }

    @Test
    void assignUser_missingUser_returnsNotFound() {
        when(userRepository.findById(20L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> corporateAccountService.assignUserToCorporateAccount(20L, 10L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoInteractions(corporateAccountRepository);
        verify(userRepository, never()).save(any());
    }

    @Test
    void assignUser_missingCorporateAccount_returnsNotFound() {
        User user = new User();
        user.setRole(Role.USER);

        when(userRepository.findById(20L)).thenReturn(Optional.of(user));
        when(corporateAccountRepository.findById(10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> corporateAccountService.assignUserToCorporateAccount(20L, 10L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void assignUser_administrator_returnsConflict() {
        User admin = new User();
        admin.setRole(Role.ADMIN);

        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        when(userRepository.findById(20L)).thenReturn(Optional.of(admin));
        when(corporateAccountRepository.findById(10L))
                .thenReturn(Optional.of(account));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> corporateAccountService.assignUserToCorporateAccount(20L, 10L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertNull(admin.getCorporateAccount());
        assertEquals(Role.ADMIN, admin.getRole());
        verify(userRepository, never()).save(any());
    }

    @Test
    void assignUser_superAdministrator_returnsConflict() {
        User superAdmin = new User();
        superAdmin.setRole(Role.SUPER_ADMIN);

        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        when(userRepository.findById(20L))
                .thenReturn(Optional.of(superAdmin));

        when(corporateAccountRepository.findById(10L))
                .thenReturn(Optional.of(account));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> corporateAccountService.assignUserToCorporateAccount(
                        20L, 10L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertNull(superAdmin.getCorporateAccount());
        assertEquals(Role.SUPER_ADMIN, superAdmin.getRole());

        verify(userRepository, never()).save(any());
    }

}
