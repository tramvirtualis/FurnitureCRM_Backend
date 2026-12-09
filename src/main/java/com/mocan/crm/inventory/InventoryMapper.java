package com.mocan.crm.inventory;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.mocan.crm.inventory.dto.InventoryResponse;
import com.mocan.crm.inventory.dto.StockMovementResponse;
import com.mocan.crm.inventory.dto.WarehouseResponse;
import com.mocan.crm.product.dto.VariantSummary;

@Mapper
interface InventoryMapper {

	WarehouseResponse toResponse(Warehouse warehouse, String storeName);

	// variant null (biến thể đã xóa) thì các trường sản phẩm là null
	@Mapping(target = "warehouseId", source = "inventory.warehouseId")
	@Mapping(target = "variantId", source = "inventory.variantId")
	@Mapping(target = "updatedAt", source = "inventory.updatedAt")
	@Mapping(target = "productId", source = "variant.productId")
	@Mapping(target = "productName", source = "variant.productName")
	@Mapping(target = "sku", source = "variant.sku")
	@Mapping(target = "variantName", source = "variant.variantName")
	@Mapping(target = "available", expression = "java(inventory.getOnHand() - inventory.getReserved())")
	InventoryResponse toResponse(Inventory inventory, String warehouseName, VariantSummary variant);

	@Mapping(target = "id", source = "movement.id")
	@Mapping(target = "variantId", source = "movement.variantId")
	@Mapping(target = "createdById", source = "movement.createdBy")
	@Mapping(target = "createdAt", source = "movement.createdAt")
	@Mapping(target = "productName", source = "variant.productName")
	@Mapping(target = "sku", source = "variant.sku")
	@Mapping(target = "variantName", source = "variant.variantName")
	StockMovementResponse toResponse(StockMovement movement, String warehouseName, VariantSummary variant,
			String createdByName);

}
