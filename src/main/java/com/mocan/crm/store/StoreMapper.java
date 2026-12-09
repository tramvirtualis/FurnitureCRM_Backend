package com.mocan.crm.store;

import org.mapstruct.Mapper;

import com.mocan.crm.store.dto.StoreResponse;

@Mapper
interface StoreMapper {

	StoreResponse toResponse(Store store);

}
