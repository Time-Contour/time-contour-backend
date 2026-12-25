package com.timecontour.identity.internal.mapper;

import com.timecontour.identity.internal.config.MapStructConfig;
import com.timecontour.identity.internal.dto.UserResponseDto;
import com.timecontour.identity.internal.domain.User;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface UserMapper {

    UserResponseDto toDto(User user);
}
