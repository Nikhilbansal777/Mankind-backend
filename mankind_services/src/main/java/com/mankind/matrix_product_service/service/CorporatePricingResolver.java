package com.mankind.matrix_product_service.service;

import com.mankind.api.user.enums.Role;
import com.mankind.mankindmatrixuserservice.model.User;
import com.mankind.mankindmatrixuserservice.service.UserContextService;
import com.mankind.matrix_product_service.model.CorporatePrice;
import com.mankind.matrix_product_service.repository.CorporatePriceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Currency;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CorporatePricingResolver {

    private final CorporatePriceRepository corporatePriceRepository;
    private final UserContextService userContextService;

    public BigDecimal resolvePrice(Long productId, BigDecimal regularPrice) {
        return regularPrice;
    }

    public BigDecimal resolvePrice(
            Long productId,
            BigDecimal regularPrice,
            String currency) {

        if (productId == null || regularPrice == null
                || currency == null || currency.isBlank()) {
            throw new IllegalArgumentException(
                    "Product ID, regular price, and currency are required");
        }

        Optional<User> currentUser = userContextService.getCurrentUser();

        if (currentUser.isEmpty()) {
            return regularPrice;
        }

        User user = currentUser.get();

        if (!user.isActive()
                || user.getRole() != Role.CORPORATE
                || user.getCorporateAccount() == null
                || !user.getCorporateAccount().isActive()) {
            return regularPrice;
        }

        Long corporateId = user.getCorporateAccount().getId();

        Optional<CorporatePrice> corporatePrice =
                corporatePriceRepository.findCurrentPrice(
                        corporateId,
                        productId,
                        LocalDateTime.now()
                );

        if (corporatePrice.isEmpty()) {
            return regularPrice;
        }

        CorporatePrice price = corporatePrice.get();

        if (!currency.equalsIgnoreCase(price.getCurrency())) {
            throw new IllegalStateException(
                    "Corporate price currency does not match inventory currency");
        }

        int fractionDigits = Currency.getInstance(currency.toUpperCase(
                java.util.Locale.ROOT)).getDefaultFractionDigits();

        if (fractionDigits < 0) {
            throw new IllegalArgumentException(
                    "Unsupported currency decimal precision: " + currency);
        }

        return BigDecimal.valueOf(price.getPriceInCents(), fractionDigits);
    }
}
