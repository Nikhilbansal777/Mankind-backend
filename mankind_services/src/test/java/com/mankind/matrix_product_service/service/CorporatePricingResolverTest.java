package com.mankind.matrix_product_service.service;

import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.CorporateAccount;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.service.UserContextService;
import com.mankind.matrix_product_service.model.CorporatePrice;
import com.mankind.matrix_product_service.repository.CorporatePriceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorporatePricingResolverTest {

    @Mock
    private CorporatePriceRepository corporatePriceRepository;

    @Mock
    private UserContextService userContextService;

    private CorporatePricingResolver resolver;

    private static final Long PRODUCT_ID = 100L;
    private static final BigDecimal REGULAR_PRICE = new BigDecimal("25.00");

    @BeforeEach
    void setUp() {
        resolver = new CorporatePricingResolver(
                corporatePriceRepository,
                userContextService
        );
    }

    private User corporateUser(Long corporateId) {
        CorporateAccount account = new CorporateAccount();
        account.setId(corporateId);

        User user = new User();
        user.setRole(Role.CORPORATE);
        user.setCorporateAccount(account);

        return user;
    }

    @Test
    void corporateUserReceivesAssignedCorporatePrice() {
        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(corporateUser(10L)));

        CorporatePrice price = new CorporatePrice();
        price.setCorporateId(10L);
        price.setProductId(PRODUCT_ID);
        price.setPriceInCents(1800L);
        price.setCurrency("USD");

        when(corporatePriceRepository.findCurrentPrice(
                eq(10L), eq(PRODUCT_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.of(price));

        assertEquals(
                new BigDecimal("18.00"),
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );
    }

    @Test
    void corporateUserWithoutSpecialPriceReceivesRegularPrice() {
        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(corporateUser(10L)));

        when(corporatePriceRepository.findCurrentPrice(
                eq(10L), eq(PRODUCT_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());

        assertEquals(
                REGULAR_PRICE,
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );
    }

    @Test
    void regularUserReceivesRegularPrice() {
        User user = new User();
        user.setRole(Role.USER);

        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(user));

        assertEquals(
                REGULAR_PRICE,
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );

        verifyNoInteractions(corporatePriceRepository);
    }

    @Test
    void corporateUserOnlyLooksUpTheirOwnCorporation() {
        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(corporateUser(20L)));

        when(corporatePriceRepository.findCurrentPrice(
                eq(20L), eq(PRODUCT_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());

        assertEquals(
                REGULAR_PRICE,
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );

        verify(corporatePriceRepository).findCurrentPrice(
                eq(20L), eq(PRODUCT_ID), any(LocalDateTime.class)
        );

        verify(corporatePriceRepository, never()).findCurrentPrice(
                eq(10L), eq(PRODUCT_ID), any(LocalDateTime.class)
        );
    }

    @Test
    void administratorReceivesRegularPrice() {
        User user = new User();
        user.setRole(Role.ADMIN);

        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(user));

        assertEquals(
                REGULAR_PRICE,
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );

        verifyNoInteractions(corporatePriceRepository);
    }

    @Test
    void unauthenticatedUserReceivesRegularPrice() {
        when(userContextService.getCurrentUser())
                .thenReturn(Optional.empty());

        assertEquals(
                REGULAR_PRICE,
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );

        verifyNoInteractions(corporatePriceRepository);
    }
    @Test
    void rejectsCorporatePriceWithDifferentCurrency() {
        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(corporateUser(10L)));

        CorporatePrice price = new CorporatePrice();
        price.setCorporateId(10L);
        price.setProductId(PRODUCT_ID);
        price.setPriceInCents(1800L);
        price.setCurrency("EUR");

        when(corporatePriceRepository.findCurrentPrice(
                eq(10L), eq(PRODUCT_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.of(price));

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class,
                () -> resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "USD, 1800, 18.00",
            "JPY, 1800, 1800",
            "KWD, 1800, 1.800"
    })
    void convertsCorporatePriceUsingCurrencyPrecision(
            String currency, long minorUnits, String expectedPrice) {

        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(corporateUser(10L)));

        CorporatePrice price = new CorporatePrice();
        price.setCorporateId(10L);
        price.setProductId(PRODUCT_ID);
        price.setPriceInCents(minorUnits);
        price.setCurrency(currency);

        when(corporatePriceRepository.findCurrentPrice(
                eq(10L), eq(PRODUCT_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.of(price));

        assertEquals(
                new BigDecimal(expectedPrice),
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, currency)
        );
    }


    @Test
    void inactiveCorporateUserReceivesRegularPrice() {
        User user = corporateUser(10L);
        user.setActive(false);

        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(user));

        assertEquals(
                REGULAR_PRICE,
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );

        verifyNoInteractions(corporatePriceRepository);
    }

    @Test
    void inactiveCorporateAccountReceivesRegularPrice() {
        User user = corporateUser(10L);
        user.getCorporateAccount().setActive(false);

        when(userContextService.getCurrentUser())
                .thenReturn(Optional.of(user));

        assertEquals(
                REGULAR_PRICE,
                resolver.resolvePrice(PRODUCT_ID, REGULAR_PRICE, "USD")
        );

        verifyNoInteractions(corporatePriceRepository);
    }


}
