package com.mankind.matrix_product_service.service;

import com.mankind.api.product.dto.corporate.CorporatePriceDTO;
import com.mankind.api.product.dto.corporate.CorporatePriceResponseDTO;
import com.mankind.mankindmatrixuserservice.repository.CorporateAccountRepository;
import com.mankind.mankindmatrixuserservice.service.UserContextService;
import com.mankind.matrix_product_service.mapper.CorporatePriceMapper;
import com.mankind.matrix_product_service.model.CorporatePrice;
import com.mankind.matrix_product_service.repository.CorporatePriceRepository;
import com.mankind.matrix_product_service.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorporatePriceServiceTest {

    @Mock
    private CorporatePriceRepository corporatePriceRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CorporateAccountRepository corporateAccountRepository;

    @Mock
    private CorporatePriceMapper corporatePriceMapper;

    @Mock
    private UserContextService userContextService;

    @InjectMocks
    private CorporatePriceService service;

    private CorporatePriceDTO dto;

    @BeforeEach
    void setUp() {
        dto = new CorporatePriceDTO();
        dto.setProductId(100L);
        dto.setPriceInCents(1999L);
        dto.setCurrency("USD");
        dto.setEffectiveFrom(LocalDateTime.of(2026, 11, 1, 0, 0));
        dto.setEffectiveTo(null);
    }

    @Test
    void adminCanCreateCorporatePrice() {
        when(userContextService.isAdmin()).thenReturn(true);
        when(corporateAccountRepository.existsById(10L)).thenReturn(true);
        when(productRepository.existsById(100L)).thenReturn(true);
        when(corporatePriceRepository
                .findByCorporateIdAndProductIdOrderByEffectiveFromDesc(10L, 100L))
                .thenReturn(List.of());

        CorporatePrice entity = new CorporatePrice();
        entity.setCorporateId(10L);
        entity.setProductId(100L);

        CorporatePriceResponseDTO response = new CorporatePriceResponseDTO();
        response.setCorporateId(10L);
        response.setProductId(100L);

        when(corporatePriceMapper.createWithCorporateId(
                dto, 10L, "admin")).thenReturn(entity);
        when(corporatePriceRepository.save(entity)).thenReturn(entity);
        when(corporatePriceMapper.toResponseDTO(entity)).thenReturn(response);

        CorporatePriceResponseDTO result =
                service.updatePrice(10L, 100L, dto, "admin");

        assertEquals(10L, result.getCorporateId());
        assertEquals(100L, result.getProductId());
        verify(corporatePriceRepository).save(entity);
    }

    @Test
    void nonAdminCannotUpdateCorporatePrice() {
        when(userContextService.isAdmin()).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> service.updatePrice(10L, 100L, dto, "user")
        );

        verifyNoInteractions(corporatePriceRepository);
    }

    @Test
    void missingCorporateAccountReturns404() {
        when(userContextService.isAdmin()).thenReturn(true);
        when(corporateAccountRepository.existsById(10L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.updatePrice(10L, 100L, dto, "admin")
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void mismatchedProductIdReturns400() {
        when(userContextService.isAdmin()).thenReturn(true);
        when(corporateAccountRepository.existsById(10L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.updatePrice(10L, 999L, dto, "admin")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void overlappingPricePeriodReturns409() {
        when(userContextService.isAdmin()).thenReturn(true);
        when(corporateAccountRepository.existsById(10L)).thenReturn(true);
        when(productRepository.existsById(100L)).thenReturn(true);

        CorporatePrice existing = new CorporatePrice();
        existing.setEffectiveFrom(LocalDateTime.of(2026, 10, 1, 0, 0));
        existing.setEffectiveTo(null);

        when(corporatePriceRepository
                .findByCorporateIdAndProductIdOrderByEffectiveFromDesc(10L, 100L))
                .thenReturn(List.of(existing));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.updatePrice(10L, 100L, dto, "admin")
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(corporatePriceRepository, never()).save(any());
    }

    @Test
    void corporateUserCanReadAssignedAccountPrice() {
        when(userContextService.canAccessCorporateAccount(10L))
                .thenReturn(true);
        when(corporateAccountRepository.existsById(10L))
                .thenReturn(true);

        CorporatePrice price = new CorporatePrice();
        price.setCorporateId(10L);
        price.setProductId(100L);

        CorporatePriceResponseDTO response = new CorporatePriceResponseDTO();
        response.setCorporateId(10L);
        response.setProductId(100L);

        when(corporatePriceRepository.findCurrentPrice(
                eq(10L), eq(100L), any(LocalDateTime.class)))
                .thenReturn(java.util.Optional.of(price));
        when(corporatePriceMapper.toResponseDTO(price))
                .thenReturn(response);

        CorporatePriceResponseDTO result =
                service.getPriceByCorpIdAndProductId(10L, 100L);

        assertEquals(10L, result.getCorporateId());
        assertEquals(100L, result.getProductId());
    }

    @Test
    void corporateUserCannotReadAnotherAccountPrice() {
        when(userContextService.canAccessCorporateAccount(20L))
                .thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> service.getPriceByCorpIdAndProductId(20L, 100L)
        );

        verifyNoInteractions(corporatePriceRepository);
    }

    @Test
    void missingCurrentPriceReturns404() {
        when(userContextService.canAccessCorporateAccount(10L))
                .thenReturn(true);
        when(corporateAccountRepository.existsById(10L))
                .thenReturn(true);
        when(corporatePriceRepository.findCurrentPrice(
                eq(10L), eq(100L), any(LocalDateTime.class)))
                .thenReturn(java.util.Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getPriceByCorpIdAndProductId(10L, 100L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void authorizedUserCanReadPriceHistory() {
        when(userContextService.canAccessCorporateAccount(10L))
                .thenReturn(true);
        when(corporateAccountRepository.existsById(10L))
                .thenReturn(true);

        CorporatePrice historicalPrice = new CorporatePrice();
        historicalPrice.setCorporateId(10L);
        historicalPrice.setProductId(100L);

        CorporatePriceResponseDTO response = new CorporatePriceResponseDTO();
        response.setCorporateId(10L);
        response.setProductId(100L);

        when(corporatePriceRepository
                .findByCorporateIdAndProductIdOrderByEffectiveFromDesc(
                        10L, 100L))
                .thenReturn(List.of(historicalPrice));
        when(corporatePriceMapper.toResponseDTOList(
                List.of(historicalPrice)))
                .thenReturn(List.of(response));

        List<CorporatePriceResponseDTO> result =
                service.getAllPriceHistoryByCorpIdAndProductId(10L, 100L);

        assertEquals(1, result.size());
        assertEquals(100L, result.get(0).getProductId());
    }

}
