package com.mocan.crm.auth;

import org.mapstruct.Mapper;

import com.mocan.crm.auth.dto.UserResponse;

@Mapper
interface UserMapper {

	UserResponse toResponse(User user);

}
