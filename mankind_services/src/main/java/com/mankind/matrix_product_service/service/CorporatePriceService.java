package com.mankind.matrix_product_service.service;

import com.mankind.api.product.dto.corporate.CorporatePriceDTO;
import com.mankind.api.product.dto.corporate.CorporatePriceResponseDTO;
import com.mankind.mankindmatrixuserservice.repository.CorporateAccountRepository;
import com.mankind.mankindmatrixuserservice.service.UserContextService;
import com.mankind.matrix_product_service.mapper.CorporatePriceMapper;
import com.mankind.matrix_product_service.model.CorporatePrice;
import com.mankind.matrix_product_service.repository.CorporatePriceRepository;
import com.mankind.matrix_product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CorporatePriceService {

    private final CorporatePriceRepository corporatePriceRepository;
    private final ProductRepository productRepository;
    private final CorporateAccountRepository corporateAccountRepository;
    private final CorporatePriceMapper corporatePriceMapper;
    private final UserContextService userContextService;

    private void verifyCorporateAccount(Long corporateId) {
        if (corporateId == null || !corporateAccountRepository.existsById(corporateId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Corporate account not found");
        }
    }

    private void verifyReadAccess(Long corporateId) {
        if (!userContextService.canAccessCorporateAccount(corporateId)) {
            throw new AccessDeniedException("Corporate account access denied");
        }
    }

    @Transactional
    public CorporatePriceResponseDTO updatePrice(
            Long corporateId,
            Long productId,
            CorporatePriceDTO dto,
            String updatedBy) {

        if (!userContextService.isAdmin()) {
            throw new AccessDeniedException(
                    "Only administrators can update corporate prices");
        }

        verifyCorporateAccount(corporateId);

        if (dto == null || productId == null
                || !productId.equals(dto.getProductId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Product ID does not match request");
        }

        if (dto.getPriceInCents() == null || dto.getPriceInCents() < 0
                || dto.getCurrency() == null || dto.getCurrency().isBlank()
                || dto.getEffectiveFrom() == null
                || (dto.getEffectiveTo() != null
                    && !dto.getEffectiveTo().isAfter(dto.getEffectiveFrom()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid corporate pricing details");
        }

        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Product not found");
        }

        List<CorporatePrice> history =
                corporatePriceRepository
                        .findByCorporateIdAndProductIdOrderByEffectiveFromDesc(
                                corporateId, productId);

        for (CorporatePrice existing : history) {
            boolean startsBeforeExistingEnds =
                    existing.getEffectiveTo() == null
                    || dto.getEffectiveFrom().isBefore(existing.getEffectiveTo());

            boolean endsAfterExistingStarts =
                    dto.getEffectiveTo() == null
                    || dto.getEffectiveTo().isAfter(existing.getEffectiveFrom());

            if (startsBeforeExistingEnds && endsAfterExistingStarts) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Corporate pricing period overlaps an existing price");
            }
        }

        CorporatePrice entity =
                corporatePriceMapper.createWithCorporateId(
                        dto, corporateId, updatedBy);

        CorporatePrice saved = corporatePriceRepository.save(entity);
        return corporatePriceMapper.toResponseDTO(saved);
    }

    @Transactional(readOnly = true)
    public CorporatePriceResponseDTO getPriceByCorpIdAndProductId(
            Long corporateId, Long productId) {

        verifyReadAccess(corporateId);
        verifyCorporateAccount(corporateId);

        CorporatePrice price = corporatePriceRepository.findCurrentPrice(
                corporateId, productId, LocalDateTime.now())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Current corporate price not found"));

        return corporatePriceMapper.toResponseDTO(price);
    }

    @Transactional(readOnly = true)
    public List<CorporatePriceResponseDTO> getAllPricesByCorpId(
            Long corporateId) {

        verifyReadAccess(corporateId);
        verifyCorporateAccount(corporateId);

        return corporatePriceMapper.toResponseDTOList(
                corporatePriceRepository.findAllCurrentPricesByCorporateId(
                        corporateId, LocalDateTime.now()));
    }

    @Transactional(readOnly = true)
    public List<CorporatePriceResponseDTO> getAllPriceHistoryByCorpIdAndProductId(
            Long corporateId, Long productId) {

        verifyReadAccess(corporateId);
        verifyCorporateAccount(corporateId);

        return corporatePriceMapper.toResponseDTOList(
                corporatePriceRepository
                        .findByCorporateIdAndProductIdOrderByEffectiveFromDesc(
                                corporateId, productId));
    }
}
