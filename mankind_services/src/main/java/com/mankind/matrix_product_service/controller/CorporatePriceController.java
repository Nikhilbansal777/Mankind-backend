package com.mankind.matrix_product_service.controller;

import com.mankind.api.product.dto.corporate.CorporatePriceDTO;
import com.mankind.api.product.dto.corporate.CorporatePriceResponseDTO;
import com.mankind.matrix_product_service.service.CorporatePriceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/corporates")
@RequiredArgsConstructor
public class CorporatePriceController {

    private final CorporatePriceService corporatePriceService;

    @PreAuthorize("@userContextService.isAdmin()")
    @PutMapping("/{corpId}/prices/{productId}")
    public ResponseEntity<CorporatePriceResponseDTO> updatePrice(
            @PathVariable Long corpId,
            @PathVariable Long productId,
            @Valid @RequestBody CorporatePriceDTO priceDTO,
            Authentication authentication) {

        String updatedBy = authenticatedUserId(authentication);

        return ResponseEntity.ok(
                corporatePriceService.updatePrice(
                        corpId, productId, priceDTO, updatedBy));
    }

    @PreAuthorize("@userContextService.canAccessCorporateAccount(#corpId)")
    @GetMapping("/{corpId}/prices/{productId}")
    public ResponseEntity<CorporatePriceResponseDTO> getPrice(
            @PathVariable Long corpId,
            @PathVariable Long productId) {

        return ResponseEntity.ok(
                corporatePriceService.getPriceByCorpIdAndProductId(
                        corpId, productId));
    }

    @PreAuthorize("@userContextService.canAccessCorporateAccount(#corpId)")
    @GetMapping("/{corpId}/prices")
    public ResponseEntity<List<CorporatePriceResponseDTO>> getAllPrices(
            @PathVariable Long corpId) {

        return ResponseEntity.ok(
                corporatePriceService.getAllPricesByCorpId(corpId));
    }

    @PreAuthorize("@userContextService.canAccessCorporateAccount(#corpId)")
    @GetMapping("/{corpId}/prices/{productId}/history")
    public ResponseEntity<List<CorporatePriceResponseDTO>> getPriceHistory(
            @PathVariable Long corpId,
            @PathVariable Long productId) {

        return ResponseEntity.ok(
                corporatePriceService
                        .getAllPriceHistoryByCorpIdAndProductId(
                                corpId, productId));
    }

    private String authenticatedUserId(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Authentication required");
        }

        return jwt.getSubject();
    }
}
