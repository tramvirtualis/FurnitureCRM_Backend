package com.mocan.crm.order;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.mocan.crm.order.dto.OrderLineResponse;
import com.mocan.crm.order.dto.OrderResponse;
import com.mocan.crm.order.dto.OrderSummaryResponse;

@Mapper
interface OrderMapper {

	@Mapping(target = "code", expression = "java(SalesOrder.codeOf(order.getId()))")
	@Mapping(target = "createdById", source = "order.createdBy")
	@Mapping(target = "lines", source = "lines")
	OrderResponse toResponse(SalesOrder order, String customerName, String ownerName, String storeName,
			String createdByName, List<OrderLineResponse> lines);

	@Mapping(target = "code", expression = "java(SalesOrder.codeOf(order.getId()))")
	OrderSummaryResponse toSummary(SalesOrder order, String customerName, String ownerName, String storeName);

	OrderLineResponse toResponse(SalesOrderLine line, String warehouseName);

}
