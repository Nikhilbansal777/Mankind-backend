package com.mankind.matrix_product_service.controller;

import com.mankind.api.product.dto.corporate.CorporatePriceResponseDTO;
import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import java.util.Optional;
import com.mankind.matrix_product_service.service.CorporatePriceService;
import com.mankind.services.MankindServicesBootstrap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = MankindServicesBootstrap.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorporatePriceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private CorporatePriceService corporatePriceService;

    @MockBean
    private UserRepository userRepository;

    @BeforeEach
    void configureAuthorizedUsers() {
        User admin = new User();
        admin.setRole(Role.ADMIN);

        CorporateAccount account = new CorporateAccount();
        account.setId(10L);

        User corporateUser = new User();
        corporateUser.setRole(Role.CORPORATE);
        corporateUser.setCorporateAccount(account);

        when(userRepository.findByKeycloakId("admin-user"))
                .thenReturn(Optional.of(admin));

        when(userRepository.findByKeycloakId("corporate-user"))
                .thenReturn(Optional.of(corporateUser));
    }


    private static final String VALID_REQUEST = """
            {
              "productId": 100,
              "priceInCents": 1999,
              "currency": "USD",
              "effectiveFrom": "2026-11-01T00:00:00"
            }
            """;

    @Test
    void unauthenticatedPriceUpdateReturns401() throws Exception {
        mockMvc.perform(put("/api/v1/corporates/10/prices/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(corporatePriceService);
    }

    @Test
    void authenticatedPriceUpdateDelegatesToService() throws Exception {
        CorporatePriceResponseDTO response = new CorporatePriceResponseDTO();
        response.setCorporateId(10L);
        response.setProductId(100L);

        when(corporatePriceService.updatePrice(
                eq(10L), eq(100L), any(), eq("admin-user")))
                .thenReturn(response);

        mockMvc.perform(put("/api/v1/corporates/10/prices/100")
                        .with(jwt().jwt(token -> token.subject("admin-user")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corporateId").value(10))
                .andExpect(jsonPath("$.productId").value(100));

        verify(corporatePriceService).updatePrice(
                eq(10L), eq(100L), any(), eq("admin-user"));
    }

    @Test
    void invalidPriceRequestReturns400() throws Exception {
        mockMvc.perform(put("/api/v1/corporates/10/prices/100")
                        .with(jwt().jwt(token -> token.subject("admin-user")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":100,\"priceInCents\":-1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corporatePriceService);
    }

    @Test
    void authenticatedUserCanRequestCurrentPrice() throws Exception {
        CorporatePriceResponseDTO response = new CorporatePriceResponseDTO();
        response.setCorporateId(10L);
        response.setProductId(100L);

        when(corporatePriceService.getPriceByCorpIdAndProductId(10L, 100L))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/corporates/10/prices/100")
                        .with(jwt().jwt(token -> token.subject("corporate-user"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corporateId").value(10));

        verify(corporatePriceService)
                .getPriceByCorpIdAndProductId(10L, 100L);
    }

    @Test
    void authenticatedUserCanRequestPriceHistory() throws Exception {
        CorporatePriceResponseDTO response = new CorporatePriceResponseDTO();
        response.setCorporateId(10L);
        response.setProductId(100L);

        when(corporatePriceService
                .getAllPriceHistoryByCorpIdAndProductId(10L, 100L))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/corporates/10/prices/100/history")
                        .with(jwt().jwt(token -> token.subject("corporate-user"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(100));

        verify(corporatePriceService)
                .getAllPriceHistoryByCorpIdAndProductId(10L, 100L);
    }
}
