package com.timecontour.identity.internal.mapper;

import com.timecontour.identity.internal.config.MapStructConfig;
import com.timecontour.identity.internal.dto.UserResponseDto;
import com.timecontour.identity.internal.entity.User;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface UserMapper {

    /**
     * Maps the entity to the API DTO.
     */
    UserResponseDto toDto(User user);
}
