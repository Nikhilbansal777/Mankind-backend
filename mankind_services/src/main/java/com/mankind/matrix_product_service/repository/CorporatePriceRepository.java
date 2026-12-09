package com.mankind.matrix_product_service.repository;

import com.mankind.matrix_product_service.model.CorporatePrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CorporatePriceRepository extends JpaRepository<CorporatePrice, Long> {

    @Query("SELECT cp FROM CorporatePrice cp " +
           "WHERE cp.corporateId = :corporateId " +
           "AND cp.productId = :productId " +
           "AND cp.effectiveFrom <= :currentDate " +
           "AND (cp.effectiveTo IS NULL OR cp.effectiveTo > :currentDate) " +
           "AND cp.effectiveFrom = (" +
           "SELECT MAX(cp2.effectiveFrom) FROM CorporatePrice cp2 " +
           "WHERE cp2.corporateId = :corporateId " +
           "AND cp2.productId = :productId " +
           "AND cp2.effectiveFrom <= :currentDate " +
           "AND (cp2.effectiveTo IS NULL OR cp2.effectiveTo > :currentDate))")
    Optional<CorporatePrice> findCurrentPrice(
            @Param("corporateId") Long corporateId,
            @Param("productId") Long productId,
            @Param("currentDate") LocalDateTime currentDate);

    @Query("SELECT cp FROM CorporatePrice cp " +
           "WHERE cp.corporateId = :corporateId " +
           "AND cp.effectiveFrom <= :currentDate " +
           "AND (cp.effectiveTo IS NULL OR cp.effectiveTo > :currentDate) " +
           "ORDER BY cp.productId, cp.effectiveFrom DESC")
    List<CorporatePrice> findAllCurrentPricesByCorporateId(
            @Param("corporateId") Long corporateId,
            @Param("currentDate") LocalDateTime currentDate);

    List<CorporatePrice> findByCorporateIdAndProductIdOrderByEffectiveFromDesc(
            Long corporateId, Long productId);

    List<CorporatePrice> findByCorporateIdOrderByProductIdAscEffectiveFromDesc(
            Long corporateId);
}
