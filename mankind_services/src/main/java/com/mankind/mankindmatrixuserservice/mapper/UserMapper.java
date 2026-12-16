package com.mankind.mankindmatrixuserservice.mapper;

import com.mankind.api.user.dto.UserDTO;
import com.mankind.mankindmatrixuserservice.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "corporateAccountId", source = "corporateAccount.id")
    UserDTO toDto(User user);

    @Mapping(target = "corporateAccount", ignore = true)
    User toEntity(UserDTO dto);
}
