package com.mankind.mankindmatrixuserservice.service;

import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserContextServiceCorporateTest {

    @Mock
    private UserRepository userRepository;

    private UserContextService userContextService;

    @BeforeEach
    void setUp() {
        userContextService = new UserContextService(userRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(User user) {
        Jwt jwt = new Jwt(
                "test-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                java.util.Map.of("alg", "none"),
                java.util.Map.of("sub", "test-keycloak-user")
        );

        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(jwt, null)
        );

        when(userRepository.findByKeycloakId("test-keycloak-user"))
                .thenReturn(Optional.of(user));
    }

    @Test
    void admin_canAccessAnyCorporateAccount() {
        User admin = new User();
        admin.setRole(Role.ADMIN);
        authenticate(admin);

        assertTrue(userContextService.canAccessCorporateAccount(10L));
    }

    @Test
    void corporateUser_canAccessOwnAccount() {
        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        User user = new User();
        user.setRole(Role.CORPORATE);
        user.setCorporateAccount(account);
        authenticate(user);

        assertTrue(userContextService.canAccessCorporateAccount(10L));
    }

    @Test
    void corporateUser_cannotAccessAnotherAccount() {
        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        User user = new User();
        user.setRole(Role.CORPORATE);
        user.setCorporateAccount(account);
        authenticate(user);

        assertFalse(userContextService.canAccessCorporateAccount(99L));
    }

    @Test
    void regularUser_cannotAccessCorporateAccount() {
        User user = new User();
        user.setRole(Role.USER);
        authenticate(user);

        assertFalse(userContextService.canAccessCorporateAccount(10L));
    }

    @Test
    void unauthenticatedUser_cannotAccessCorporateAccount() {
        assertFalse(userContextService.canAccessCorporateAccount(10L));
        verifyNoInteractions(userRepository);
    }

    @Test
    void nullCorporateAccountId_isRejected() {
        assertFalse(userContextService.canAccessCorporateAccount(null));
        verifyNoInteractions(userRepository);
    }

    @Test
    void corporateUser_withoutAssignedAccount_isRejected() {
        User user = new User();
        user.setRole(Role.CORPORATE);
        authenticate(user);

        assertFalse(userContextService.canAccessCorporateAccount(10L));
    }

    @Test
    void inactiveCorporateUser_cannotAccessOwnAccount() {
        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        User user = new User();
        user.setRole(Role.CORPORATE);
        user.setCorporateAccount(account);
        user.setActive(false);
        authenticate(user);

        assertFalse(userContextService.canAccessCorporateAccount(10L));
    }

    @Test
    void corporateUser_cannotAccessInactiveCorporateAccount() {
        CorporateAccount account = new CorporateAccount();
        account.setId(10L);
        account.setActive(false);

        User user = new User();
        user.setRole(Role.CORPORATE);
        user.setCorporateAccount(account);
        authenticate(user);

        assertFalse(userContextService.canAccessCorporateAccount(10L));
    }

}
