package com.mankind.matrix_product_service.controller;

import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.repository.UserRepository;
import com.mankind.matrix_product_service.service.CorporatePriceService;
import com.mankind.services.MankindServicesBootstrap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = MankindServicesBootstrap.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorporatePriceSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private CorporatePriceService corporatePriceService;

    private User corporateUser(Long corporateId) {
        CorporateAccount account = new CorporateAccount();
        account.setId(corporateId);

        User user = new User();
        user.setRole(Role.CORPORATE);
        user.setCorporateAccount(account);
        return user;
    }

    @Test
    void corporateUserCannotAccessAnotherCorporateAccount() throws Exception {
        when(userRepository.findByKeycloakId("corporate-user"))
                .thenReturn(Optional.of(corporateUser(10L)));

        mockMvc.perform(get("/api/v1/corporates/20/prices/100")
                        .with(jwt().jwt(token -> token.subject("corporate-user"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void regularUserCannotAccessCorporatePricing() throws Exception {
        User regularUser = new User();
        regularUser.setRole(Role.USER);

        when(userRepository.findByKeycloakId("regular-user"))
                .thenReturn(Optional.of(regularUser));

        mockMvc.perform(get("/api/v1/corporates/10/prices/100")
                        .with(jwt().jwt(token -> token.subject("regular-user"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedUserCannotAccessCorporatePricing() throws Exception {
        mockMvc.perform(get("/api/v1/corporates/10/prices/100"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(corporatePriceService);
    }
}
