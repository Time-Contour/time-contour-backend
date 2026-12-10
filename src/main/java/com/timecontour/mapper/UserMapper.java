package com.timecontour.mapper;

import com.timecontour.config.MapStructConfig;
import com.timecontour.dto.UserResponseDto;
import com.timecontour.entity.User;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface UserMapper {

    UserResponseDto toDto(User user);
}
