package com.mocan.crm.product;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.product.dto.VariantOptionResponse;

import lombok.RequiredArgsConstructor;

/**
 * Quy tắc giá trị thuộc tính của biến thể, dùng chung cho sửa biến thể, đổi loại sản phẩm và sửa bộ thuộc tính:
 * mỗi thuộc tính trong bộ của loại chọn tối đa một giá trị, thuộc tính bắt buộc phải chọn,
 * tên biến thể ghép từ các giá trị theo thứ tự của bộ.
 */
@Component
@RequiredArgsConstructor
class VariantOptions {

	static final String OPTIONS_INVALID = "PRODUCT_VARIANT_OPTIONS_INVALID";
	static final String NAME_REQUIRED = "PRODUCT_VARIANT_NAME_REQUIRED";
	static final String CATEGORY_MISMATCH = "PRODUCT_CATEGORY_ATTRIBUTES_MISMATCH";

	private static final int MAX_NAME_LENGTH = 150;
	private static final String SEPARATOR = ", ";

	private final CategoryAttributeRepository categoryAttributeRepository;
	private final ProductAttributeRepository attributeRepository;
	private final AttributeValueRepository valueRepository;

	/**
	 * Giá trị đã kiểm tra của một biến thể. {@code key} là id giá trị sắp tăng dần, null khi tên gõ tự do.
	 */
	record Choice(Set<VariantOption> options, String name, String key) {
	}

	List<CategoryAttribute> setOf(ProductCategory category) {
		return categoryAttributeRepository.findByCategoryOrderByPositionAsc(category);
	}

	// current: giá trị biến thể đang có, được giữ lại kể cả khi đã ngừng dùng
	Choice choose(ProductCategory category, List<Long> valueIds, String name, Set<VariantOption> current) {
		List<CategoryAttribute> set = setOf(category);
		List<Long> ids = valueIds.stream().distinct().toList();
		Map<Long, AttributeValue> values = valuesById(ids);
		if (values.size() != ids.size()) {
			throw invalid("Có giá trị thuộc tính không tồn tại.");
		}

		Set<Long> inSet = set.stream().map(CategoryAttribute::getAttributeId).collect(Collectors.toSet());
		Set<Long> kept = current.stream().map(VariantOption::getValueId).collect(Collectors.toSet());
		Map<Long, AttributeValue> byAttribute = new HashMap<>();
		for (AttributeValue value : values.values()) {
			if (!inSet.contains(value.getAttributeId())) {
				throw invalid("Giá trị \"" + value.getValue() + "\" không thuộc bộ thuộc tính của loại sản phẩm này.");
			}
			if (byAttribute.put(value.getAttributeId(), value) != null) {
				throw invalid("Mỗi thuộc tính chỉ chọn một giá trị.");
			}
			if (!value.isActive() && !kept.contains(value.getId())) {
				throw invalid("Giá trị \"" + value.getValue() + "\" đã ngừng dùng.");
			}
		}

		List<Long> missing = set.stream().filter(CategoryAttribute::isRequired)
				.map(CategoryAttribute::getAttributeId)
				.filter(attributeId -> !byAttribute.containsKey(attributeId))
				.toList();
		if (!missing.isEmpty()) {
			throw invalid("Chưa chọn " + String.join(", ", attributeNames(missing)) + ".");
		}

		if (byAttribute.isEmpty()) {
			if (name == null || name.isBlank()) {
				throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, NAME_REQUIRED,
						"Vui lòng nhập tên biến thể hoặc chọn giá trị thuộc tính.");
			}
			return new Choice(Set.of(), name.trim(), null);
		}

		Set<VariantOption> options = values.values().stream()
				.map(v -> new VariantOption(v.getAttributeId(), v.getId()))
				.collect(Collectors.toSet());
		return new Choice(options, nameOf(options, set, values), keyOf(options));
	}

	/**
	 * Mọi biến thể phải khớp bộ thuộc tính (dùng trước khi đổi loại sản phẩm hoặc sửa bộ):
	 * không dùng thuộc tính ngoài bộ và có đủ thuộc tính bắt buộc.
	 */
	void checkFits(Collection<ProductVariant> variants, List<CategoryAttribute> set) {
		Set<Long> inSet = set.stream().map(CategoryAttribute::getAttributeId).collect(Collectors.toSet());
		Set<Long> required = set.stream().filter(CategoryAttribute::isRequired)
				.map(CategoryAttribute::getAttributeId).collect(Collectors.toSet());
		List<ProductVariant> misfits = variants.stream().filter(v -> {
			Set<Long> used = v.getOptions().stream().map(VariantOption::getAttributeId).collect(Collectors.toSet());
			return !inSet.containsAll(used) || !used.containsAll(required);
		}).toList();
		if (!misfits.isEmpty()) {
			throw new BusinessException(HttpStatus.CONFLICT, CATEGORY_MISMATCH,
					misfits.size() + " biến thể chưa khớp bộ thuộc tính (ví dụ " + misfits.get(0).getSku()
							+ "). Sửa các biến thể đó trước.");
		}
	}

	// Ghép lại tên các biến thể có chọn thuộc tính, theo bộ thuộc tính (có thể là bộ mới chưa lưu)
	void refreshNames(Collection<ProductVariant> variants, List<CategoryAttribute> set) {
		Set<Long> valueIds = variants.stream().flatMap(v -> v.getOptions().stream())
				.map(VariantOption::getValueId).collect(Collectors.toSet());
		Map<Long, AttributeValue> values = valuesById(valueIds);
		variants.stream().filter(v -> !v.getOptions().isEmpty())
				.forEach(v -> v.rename(nameOf(v.getOptions(), set, values)));
	}

	// Giá trị theo thứ tự thuộc tính trong bộ; thuộc tính ngoài bộ (không nên có) xếp cuối
	List<VariantOptionResponse> describe(Set<VariantOption> options, List<CategoryAttribute> set,
			Map<Long, AttributeValue> values, Map<Long, String> attributeNames) {
		return sorted(options, set).stream()
				.map(o -> new VariantOptionResponse(o.getAttributeId(), attributeNames.get(o.getAttributeId()),
						o.getValueId(), values.get(o.getValueId()).getValue()))
				.toList();
	}

	Map<Long, AttributeValue> valuesById(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return valueRepository.findAllById(ids).stream()
				.collect(Collectors.toMap(AttributeValue::getId, Function.identity()));
	}

	Map<Long, String> attributeNamesById(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return attributeRepository.findAllById(new HashSet<>(ids)).stream()
				.collect(Collectors.toMap(ProductAttribute::getId, ProductAttribute::getName));
	}

	private String nameOf(Set<VariantOption> options, List<CategoryAttribute> set, Map<Long, AttributeValue> values) {
		String name = sorted(options, set).stream()
				.map(o -> values.get(o.getValueId()).getValue())
				.collect(Collectors.joining(SEPARATOR));
		if (name.length() > MAX_NAME_LENGTH) {
			throw invalid("Tên biến thể ghép từ các giá trị dài quá " + MAX_NAME_LENGTH + " ký tự: " + name);
		}
		return name;
	}

	private static List<VariantOption> sorted(Set<VariantOption> options, List<CategoryAttribute> set) {
		Map<Long, Integer> positions = set.stream()
				.collect(Collectors.toMap(CategoryAttribute::getAttributeId, CategoryAttribute::getPosition));
		return options.stream()
				.sorted(Comparator.comparing((VariantOption o) -> positions.getOrDefault(o.getAttributeId(), Integer.MAX_VALUE))
						.thenComparing(VariantOption::getAttributeId))
				.toList();
	}

	private static String keyOf(Set<VariantOption> options) {
		return options.stream().map(VariantOption::getValueId).sorted()
				.map(String::valueOf).collect(Collectors.joining("-"));
	}

	private List<String> attributeNames(List<Long> attributeIds) {
		Map<Long, String> names = attributeNamesById(attributeIds);
		return attributeIds.stream().map(names::get).toList();
	}

	private static BusinessException invalid(String message) {
		return new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, OPTIONS_INVALID, message);
	}

}
