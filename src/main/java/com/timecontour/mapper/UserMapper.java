package com.timecontour.mapper;

import com.timecontour.config.MapStructConfig;
import com.timecontour.dto.KeycloakUserEventDto;
import com.timecontour.dto.UserResponseDto;
import com.timecontour.entity.User;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface UserMapper {

    @BeanMapping(ignoreByDefault = true)
    @Mapping(source = "event.userId", target = "keycloakId")
    @Mapping(source = "email", target = "email")
    User toEntity(KeycloakUserEventDto event, String email);

    UserResponseDto toDto(User user);

}