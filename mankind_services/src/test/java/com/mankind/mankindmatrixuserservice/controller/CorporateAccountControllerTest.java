package com.mankind.mankindmatrixuserservice.controller;

import com.mankind.services.MankindServicesBootstrap;
import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.repository.UserRepository;
import com.mankind.mankindmatrixuserservice.service.CorporateAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = MankindServicesBootstrap.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorporateAccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private CorporateAccountService corporateAccountService;

    private static final String REQUEST = """
            {
              "corporateName": "Acme Corporation",
              "dateOfJoining": "2026-10-27"
            }
            """;

    @Test
    void unauthenticatedRequest_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/corporate-accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(corporateAccountService);
    }

    @Test
    void regularUser_returnsForbidden() throws Exception {
        User user = new User();
        user.setRole(Role.USER);

        when(userRepository.findByKeycloakId("regular-user"))
                .thenReturn(Optional.of(user));

        mockMvc.perform(post("/corporate-accounts")
                        .with(jwt().jwt(token -> token.subject("regular-user")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isForbidden());

        verifyNoInteractions(corporateAccountService);
    }

    @Test
    void administrator_canCreateCorporateAccount() throws Exception {
        User admin = new User();
        admin.setRole(Role.ADMIN);

        when(userRepository.findByKeycloakId("admin-user"))
                .thenReturn(Optional.of(admin));

        CorporateAccount account = new CorporateAccount();
        account.setId(10L);
        account.setCorporateName("Acme Corporation");
        account.setDateOfJoining(LocalDate.of(2026, 10, 27));

        when(corporateAccountService.createCorporateAccount(any()))
                .thenReturn(account);

        mockMvc.perform(post("/corporate-accounts")
                        .with(jwt().jwt(token -> token.subject("admin-user")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.corporateName").value("Acme Corporation"));

        verify(corporateAccountService).createCorporateAccount(any());
    }

    @Test
    void invalidRequest_returnsBadRequest() throws Exception {
        User admin = new User();
        admin.setRole(Role.ADMIN);

        when(userRepository.findByKeycloakId("admin-user"))
                .thenReturn(Optional.of(admin));

        mockMvc.perform(post("/corporate-accounts")
                        .with(jwt().jwt(token -> token.subject("admin-user")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"corporateName\":\"\",\"dateOfJoining\":null}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corporateAccountService);
    }

    @Test
    void unauthenticatedAssignment_returnsUnauthorized() throws Exception {
        mockMvc.perform(put("/corporate-accounts/10/users/20"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(corporateAccountService);
    }

    @Test
    void regularUserAssignment_returnsForbidden() throws Exception {
        User regularUser = new User();
        regularUser.setRole(Role.USER);

        when(userRepository.findByKeycloakId("regular-user"))
                .thenReturn(Optional.of(regularUser));

        mockMvc.perform(put("/corporate-accounts/10/users/20")
                .with(jwt().jwt(token -> token.subject("regular-user"))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(corporateAccountService);
    }

    @Test
    void administrator_canAssignCorporateUser() throws Exception {
        User admin = new User();
        admin.setRole(Role.ADMIN);

        when(userRepository.findByKeycloakId("admin-user"))
                .thenReturn(Optional.of(admin));

        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        User corporateUser = new User();
        corporateUser.setId(20L);
        corporateUser.setRole(Role.CORPORATE);
        corporateUser.setCorporateAccount(account);

        when(corporateAccountService.assignUserToCorporateAccount(20L, 10L))
                .thenReturn(corporateUser);

        mockMvc.perform(put("/corporate-accounts/10/users/20")
                .with(jwt().jwt(token -> token.subject("admin-user"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(20))
                .andExpect(jsonPath("$.corporateAccountId").value(10))
                .andExpect(jsonPath("$.role").value("CORPORATE"));

        verify(corporateAccountService).assignUserToCorporateAccount(20L, 10L);
    }
}
