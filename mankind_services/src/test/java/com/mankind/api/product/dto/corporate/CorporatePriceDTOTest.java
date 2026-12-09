package com.mankind.api.product.dto.corporate;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class CorporatePriceDTOTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private CorporatePriceDTO validRequest() {
        CorporatePriceDTO dto = new CorporatePriceDTO();
        dto.setProductId(1L);
        dto.setPriceInCents(1999L);
        dto.setCurrency("USD");
        dto.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0));
        dto.setEffectiveTo(LocalDateTime.of(2026, 12, 31, 0, 0));
        return dto;
    }

    @Test
    void validRequest_passesValidation() {
        assertTrue(validator.validate(validRequest()).isEmpty());
    }

    @Test
    void negativePrice_isRejected() {
        CorporatePriceDTO dto = validRequest();
        dto.setPriceInCents(-1L);
        assertFalse(validator.validate(dto).isEmpty());
    }

    @Test
    void zeroPrice_isAllowed() {
        CorporatePriceDTO dto = validRequest();
        dto.setPriceInCents(0L);
        assertTrue(validator.validate(dto).isEmpty());
    }

    @Test
    void invalidCurrency_isRejected() {
        CorporatePriceDTO dto = validRequest();
        dto.setCurrency("XYZ");
        assertFalse(validator.validate(dto).isEmpty());
    }

    @Test
    void lowercaseCurrency_isRejected() {
        CorporatePriceDTO dto = validRequest();
        dto.setCurrency("usd");
        assertFalse(validator.validate(dto).isEmpty());
    }

    @Test
    void endDateBeforeStartDate_isRejected() {
        CorporatePriceDTO dto = validRequest();
        dto.setEffectiveTo(LocalDateTime.of(2025, 12, 31, 0, 0));
        assertFalse(validator.validate(dto).isEmpty());
    }

    @Test
    void equalEffectiveDates_areRejected() {
        CorporatePriceDTO dto = validRequest();
        dto.setEffectiveTo(dto.getEffectiveFrom());
        assertFalse(validator.validate(dto).isEmpty());
    }

    @Test
    void nullEndDate_isAllowed() {
        CorporatePriceDTO dto = validRequest();
        dto.setEffectiveTo(null);
        assertTrue(validator.validate(dto).isEmpty());
    }

    @Test
    void missingProductId_isRejected() {
        CorporatePriceDTO dto = validRequest();
        dto.setProductId(null);
        assertFalse(validator.validate(dto).isEmpty());
    }

    @Test
    void missingEffectiveFrom_isRejected() {
        CorporatePriceDTO dto = validRequest();
        dto.setEffectiveFrom(null);
        assertFalse(validator.validate(dto).isEmpty());
    }
}
