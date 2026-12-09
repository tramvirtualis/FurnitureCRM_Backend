package com.mocan.crm.auth;

import org.mapstruct.Mapper;

import com.mocan.crm.auth.dto.TeamResponse;
import com.mocan.crm.auth.dto.UserResponse;

@Mapper
interface UserMapper {

	UserResponse toResponse(User user, String teamName);

	TeamResponse toResponse(Team team, String managerName, String storeName, long memberCount);

}
