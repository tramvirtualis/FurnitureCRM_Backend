package com.mocan.crm.customer;

import org.mapstruct.Mapper;

import com.mocan.crm.customer.dto.CustomerResponse;

@Mapper
interface CustomerMapper {

	CustomerResponse toResponse(Customer customer, String ownerName);

}
