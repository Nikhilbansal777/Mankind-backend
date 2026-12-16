package com.mankind.mankindmatrixuserservice.mapper;


import com.mankind.api.user.dto.UpdateUserDTO;
import com.mankind.mankindmatrixuserservice.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserUpdateMapper {
    UpdateUserDTO toDto(User user);

    @Mapping(target = "corporateAccount", ignore = true)
    User toEntity(UpdateUserDTO dto);

}
