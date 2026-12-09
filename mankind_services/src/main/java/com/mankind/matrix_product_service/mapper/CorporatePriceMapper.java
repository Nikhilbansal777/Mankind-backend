package com.mankind.matrix_product_service.mapper;

import com.mankind.api.product.dto.corporate.CorporatePriceDTO;
import com.mankind.api.product.dto.corporate.CorporatePriceResponseDTO;
import com.mankind.matrix_product_service.model.CorporatePrice;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(
    componentModel = "spring",
    unmappedTargetPolicy = ReportingPolicy.IGNORE,
    uses = {ProductMapper.class}
)
public interface CorporatePriceMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "corporateId", ignore = true)
    @Mapping(target = "productId", ignore = true)
    @Mapping(target = "product", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    CorporatePrice toEntity(CorporatePriceDTO dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "corporateId", ignore = true)
    @Mapping(target = "productId", ignore = true)
    @Mapping(target = "product", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    void updateEntityFromDTO(
        CorporatePriceDTO dto,
        @MappingTarget CorporatePrice entity
    );

    CorporatePriceResponseDTO toResponseDTO(CorporatePrice entity);

    List<CorporatePriceResponseDTO> toResponseDTOList(
        List<CorporatePrice> entities
    );

    default CorporatePrice createWithCorporateId(
        CorporatePriceDTO dto,
        Long corporateId,
        String updatedBy
    ) {
        if (dto == null) {
            return null;
        }

        CorporatePrice entity = toEntity(dto);
        entity.setProductId(dto.getProductId());
        entity.setCorporateId(corporateId);
        entity.setUpdatedBy(updatedBy);

        return entity;
    }
}
