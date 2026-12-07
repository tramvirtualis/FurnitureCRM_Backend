package com.mocan.crm.product;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.product.dto.AttributeValueRequest;
import com.mocan.crm.product.dto.AttributeValueResponse;
import com.mocan.crm.product.dto.CategoryAttributeResponse;
import com.mocan.crm.product.dto.CategoryAttributesRequest;
import com.mocan.crm.product.dto.CategoryAttributesResponse;
import com.mocan.crm.product.dto.ProductAttributeRequest;
import com.mocan.crm.product.dto.ProductAttributeResponse;

import lombok.RequiredArgsConstructor;

/**
 * Danh mục thuộc tính dùng chung và bộ thuộc tính của từng loại sản phẩm.
 * Giá trị đã có biến thể dùng thì không xóa được, chỉ ngừng dùng; đổi tên giá trị thì tên biến thể được ghép lại.
 */
@Service
@RequiredArgsConstructor
class ProductAttributeService {

	static final String ATTRIBUTE_NOT_FOUND = "PRODUCT_ATTRIBUTE_NOT_FOUND";
	static final String VALUE_NOT_FOUND = "PRODUCT_ATTRIBUTE_VALUE_NOT_FOUND";
	static final String ATTRIBUTE_EXISTS = "PRODUCT_ATTRIBUTE_EXISTS";
	static final String VALUE_EXISTS = "PRODUCT_ATTRIBUTE_VALUE_EXISTS";
	static final String ATTRIBUTE_IN_USE = "PRODUCT_ATTRIBUTE_IN_USE";
	static final String VALUE_IN_USE = "PRODUCT_ATTRIBUTE_VALUE_IN_USE";
	static final String CATEGORY_ATTRIBUTES_INVALID = "PRODUCT_CATEGORY_ATTRIBUTES_INVALID";

	private final ProductAttributeRepository attributeRepository;
	private final AttributeValueRepository valueRepository;
	private final CategoryAttributeRepository categoryAttributeRepository;
	private final ProductRepository productRepository;
	private final ProductVariantRepository variantRepository;
	private final VariantOptions variantOptions;

	// ----- Thuộc tính -----

	@Transactional(readOnly = true)
	public List<ProductAttributeResponse> list() {
		List<ProductAttribute> attributes = attributeRepository.findAllByOrderByNameAscIdAsc();
		Map<Long, List<AttributeValue>> values = valuesByAttribute(attributes.stream().map(ProductAttribute::getId).toList());
		Map<Long, List<ProductCategory>> categories = categoryAttributeRepository.findAllByOrderByCategoryAscPositionAsc()
				.stream().collect(Collectors.groupingBy(CategoryAttribute::getAttributeId,
						Collectors.mapping(CategoryAttribute::getCategory, Collectors.toList())));
		return attributes.stream()
				.map(a -> toResponse(a, values.getOrDefault(a.getId(), List.of()),
						categories.getOrDefault(a.getId(), List.of())))
				.toList();
	}

	@Transactional(readOnly = true)
	public ProductAttributeResponse get(Long id) {
		return toResponse(findAttribute(id));
	}

	@Transactional
	public ProductAttributeResponse create(ProductAttributeRequest request) {
		if (attributeRepository.existsByNameIgnoreCase(request.name().trim())) {
			throw attributeExists(request.name());
		}
		List<String> names = request.values() == null ? List.of() : request.values().stream().map(String::trim).toList();
		Set<String> seen = new HashSet<>();
		for (String name : names) {
			if (!seen.add(name.toLowerCase(Locale.ROOT))) {
				throw valueExists(name);
			}
		}
		ProductAttribute attribute = saveAttribute(new ProductAttribute(request.name()), request.name());
		List<AttributeValue> values = new ArrayList<>();
		for (int i = 0; i < names.size(); i++) {
			values.add(new AttributeValue(attribute.getId(), names.get(i), i + 1));
		}
		valueRepository.saveAll(values);
		return toResponse(attribute);
	}

	@Transactional
	public ProductAttributeResponse rename(Long id, ProductAttributeRequest request) {
		ProductAttribute attribute = findAttribute(id);
		if (attributeRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
			throw attributeExists(request.name());
		}
		attribute.rename(request.name());
		return toResponse(saveAttribute(attribute, request.name()));
	}

	@Transactional
	public void delete(Long id) {
		ProductAttribute attribute = findAttribute(id);
		List<ProductCategory> categories = categoryAttributeRepository.findByAttributeId(id).stream()
				.map(CategoryAttribute::getCategory).toList();
		if (!categories.isEmpty()) {
			throw new BusinessException(HttpStatus.CONFLICT, ATTRIBUTE_IN_USE,
					"Thuộc tính đang nằm trong bộ thuộc tính của loại " + categories.stream().map(Enum::name)
							.collect(Collectors.joining(", ")) + ". Bỏ khỏi các bộ đó trước.");
		}
		if (valueRepository.isAttributeUsed(id)) {
			throw new BusinessException(HttpStatus.CONFLICT, ATTRIBUTE_IN_USE,
					"Thuộc tính đã có biến thể dùng nên không xóa được.");
		}
		valueRepository.deleteByAttributeId(id);
		attributeRepository.delete(attribute);
	}

	// ----- Giá trị -----

	@Transactional
	public AttributeValueResponse addValue(Long attributeId, AttributeValueRequest request) {
		findAttribute(attributeId);
		String name = request.value().trim();
		if (valueRepository.existsByAttributeIdAndValueIgnoreCase(attributeId, name)) {
			throw valueExists(name);
		}
		AttributeValue value = new AttributeValue(attributeId, name, valueRepository.maxPosition(attributeId) + 1);
		if (Boolean.FALSE.equals(request.active())) {
			value.setActive(false);
		}
		return toResponse(saveValue(value, name));
	}

	@Transactional
	public AttributeValueResponse updateValue(Long attributeId, Long valueId, AttributeValueRequest request) {
		AttributeValue value = findValue(attributeId, valueId);
		String name = request.value().trim();
		if (valueRepository.existsByAttributeIdAndValueIgnoreCaseAndIdNot(attributeId, name, valueId)) {
			throw valueExists(name);
		}
		boolean renamed = !value.getValue().equals(name);
		value.rename(name);
		if (request.active() != null) {
			value.setActive(request.active());
		}
		saveValue(value, name);
		if (renamed) {
			refreshNamesUsing(valueId);
		}
		return toResponse(value);
	}

	@Transactional
	public void deleteValue(Long attributeId, Long valueId) {
		AttributeValue value = findValue(attributeId, valueId);
		if (valueRepository.isUsed(valueId)) {
			throw new BusinessException(HttpStatus.CONFLICT, VALUE_IN_USE,
					"Giá trị \"" + value.getValue() + "\" đã có biến thể dùng. Hãy chuyển sang ngừng dùng thay vì xóa.");
		}
		valueRepository.delete(value);
	}

	// ----- Bộ thuộc tính theo loại -----

	@Transactional(readOnly = true)
	public List<CategoryAttributesResponse> listCategories() {
		Map<ProductCategory, List<CategoryAttribute>> sets = categoryAttributeRepository
				.findAllByOrderByCategoryAscPositionAsc().stream()
				.collect(Collectors.groupingBy(CategoryAttribute::getCategory));
		List<Long> attributeIds = sets.values().stream().flatMap(List::stream)
				.map(CategoryAttribute::getAttributeId).distinct().toList();
		Map<Long, String> names = variantOptions.attributeNamesById(attributeIds);
		Map<Long, List<AttributeValue>> values = valuesByAttribute(attributeIds);
		return Arrays.stream(ProductCategory.values())
				.map(c -> toResponse(c, sets.getOrDefault(c, List.of()), names, values))
				.toList();
	}

	@Transactional(readOnly = true)
	public CategoryAttributesResponse getCategory(ProductCategory category) {
		return toResponse(category, variantOptions.setOf(category));
	}

	/**
	 * Thay cả bộ. Mọi biến thể đang bán của loại này phải khớp bộ mới; đổi thứ tự thì tên biến thể được ghép lại.
	 */
	@Transactional
	public CategoryAttributesResponse replaceCategory(ProductCategory category, CategoryAttributesRequest request) {
		List<Long> attributeIds = request.attributes().stream().map(CategoryAttributesRequest.Item::attributeId).toList();
		if (new HashSet<>(attributeIds).size() != attributeIds.size()) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, CATEGORY_ATTRIBUTES_INVALID,
					"Mỗi thuộc tính chỉ có một lần trong bộ.");
		}
		if (attributeRepository.findAllById(attributeIds).size() != attributeIds.size()) {
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, CATEGORY_ATTRIBUTES_INVALID,
					"Có thuộc tính không tồn tại.");
		}

		List<CategoryAttribute> next = new ArrayList<>();
		for (int i = 0; i < request.attributes().size(); i++) {
			CategoryAttributesRequest.Item item = request.attributes().get(i);
			next.add(new CategoryAttribute(category, item.attributeId(), i + 1, item.required()));
		}
		List<ProductVariant> variants = variantRepository.findByCategory(category);
		variantOptions.checkFits(variants, next);

		List<Long> currentOrder = variantOptions.setOf(category).stream().map(CategoryAttribute::getAttributeId).toList();
		categoryAttributeRepository.deleteByCategory(category);
		categoryAttributeRepository.saveAll(next);
		if (!currentOrder.equals(attributeIds)) {
			variantOptions.refreshNames(variants, next);
		}
		return toResponse(category, next);
	}

	// Tên biến thể ghép theo bộ thuộc tính của loại sản phẩm chứa biến thể đó
	private void refreshNamesUsing(Long valueId) {
		List<ProductVariant> variants = variantRepository.findUsingValue(valueId);
		if (variants.isEmpty()) {
			return;
		}
		Map<Long, ProductCategory> categoryOfProduct = productRepository
				.findAllById(variants.stream().map(ProductVariant::getProductId).collect(Collectors.toSet()))
				.stream().collect(Collectors.toMap(Product::getId, Product::getCategory));
		variants.stream()
				.filter(v -> categoryOfProduct.containsKey(v.getProductId()))
				.collect(Collectors.groupingBy(v -> categoryOfProduct.get(v.getProductId())))
				.forEach((category, inCategory) -> variantOptions.refreshNames(inCategory, variantOptions.setOf(category)));
	}

	private ProductAttribute findAttribute(Long id) {
		return attributeRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
				ATTRIBUTE_NOT_FOUND, "Không tìm thấy thuộc tính."));
	}

	private AttributeValue findValue(Long attributeId, Long valueId) {
		return valueRepository.findByIdAndAttributeId(valueId, attributeId)
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, VALUE_NOT_FOUND,
						"Không tìm thấy giá trị thuộc tính."));
	}

	// Unique index (không phân biệt hoa thường) là chốt cuối khi hai request trùng tên một lúc
	private ProductAttribute saveAttribute(ProductAttribute attribute, String name) {
		try {
			return attributeRepository.saveAndFlush(attribute);
		} catch (DataIntegrityViolationException e) {
			throw attributeExists(name);
		}
	}

	private AttributeValue saveValue(AttributeValue value, String name) {
		try {
			return valueRepository.saveAndFlush(value);
		} catch (DataIntegrityViolationException e) {
			throw valueExists(name);
		}
	}

	private Map<Long, List<AttributeValue>> valuesByAttribute(List<Long> attributeIds) {
		if (attributeIds.isEmpty()) {
			return Map.of();
		}
		return valueRepository.findByAttributeIdInOrderByPositionAscIdAsc(attributeIds).stream()
				.collect(Collectors.groupingBy(AttributeValue::getAttributeId));
	}

	private ProductAttributeResponse toResponse(ProductAttribute attribute) {
		List<ProductCategory> categories = categoryAttributeRepository.findByAttributeId(attribute.getId()).stream()
				.map(CategoryAttribute::getCategory).sorted().toList();
		return toResponse(attribute, valuesByAttribute(List.of(attribute.getId())).getOrDefault(attribute.getId(), List.of()),
				categories);
	}

	private static ProductAttributeResponse toResponse(ProductAttribute attribute, List<AttributeValue> values,
			List<ProductCategory> categories) {
		return new ProductAttributeResponse(attribute.getId(), attribute.getName(),
				values.stream().map(ProductAttributeService::toResponse).toList(), categories,
				attribute.getCreatedAt(), attribute.getUpdatedAt());
	}

	private CategoryAttributesResponse toResponse(ProductCategory category, List<CategoryAttribute> set) {
		List<Long> attributeIds = set.stream().map(CategoryAttribute::getAttributeId).toList();
		return toResponse(category, set, variantOptions.attributeNamesById(attributeIds), valuesByAttribute(attributeIds));
	}

	private static CategoryAttributesResponse toResponse(ProductCategory category, List<CategoryAttribute> set,
			Map<Long, String> names, Map<Long, List<AttributeValue>> values) {
		return new CategoryAttributesResponse(category, set.stream()
				.map(a -> new CategoryAttributeResponse(a.getAttributeId(), names.get(a.getAttributeId()), a.isRequired(),
						values.getOrDefault(a.getAttributeId(), List.of()).stream()
								.map(ProductAttributeService::toResponse).toList()))
				.toList());
	}

	private static AttributeValueResponse toResponse(AttributeValue value) {
		return new AttributeValueResponse(value.getId(), value.getValue(), value.isActive());
	}

	private static BusinessException attributeExists(String name) {
		return new BusinessException(HttpStatus.CONFLICT, ATTRIBUTE_EXISTS, "Đã có thuộc tính " + name.trim() + ".");
	}

	private static BusinessException valueExists(String value) {
		return new BusinessException(HttpStatus.CONFLICT, VALUE_EXISTS, "Thuộc tính đã có giá trị " + value.trim() + ".");
	}

}
