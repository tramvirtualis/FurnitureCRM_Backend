package com.mocan.crm.product;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.web.PageResponse;
import com.mocan.crm.product.ProductVariantRepository.VariantStats;
import com.mocan.crm.product.dto.CreateProductRequest;
import com.mocan.crm.product.dto.ProductResponse;
import com.mocan.crm.product.dto.ProductSearchRequest;
import com.mocan.crm.product.dto.ProductSummaryResponse;
import com.mocan.crm.product.dto.ProductVariantRequest;
import com.mocan.crm.product.dto.ProductVariantResponse;
import com.mocan.crm.product.dto.UpdateProductRequest;
import com.mocan.crm.product.dto.VariantSummary;

import lombok.RequiredArgsConstructor;

/**
 * Danh mục sản phẩm và biến thể. Ai đăng nhập cũng xem được; controller giới hạn quyền sửa.
 * Sản phẩm luôn còn ít nhất một biến thể; xóa sản phẩm thì xóa mềm cả các biến thể.
 * Giá trị thuộc tính của biến thể theo quy tắc trong {@link VariantOptions}.
 */
@Service
@RequiredArgsConstructor
public class ProductService {

	static final String PRODUCT_NOT_FOUND = "PRODUCT_NOT_FOUND";
	static final String VARIANT_NOT_FOUND = "PRODUCT_VARIANT_NOT_FOUND";
	static final String SKU_EXISTS = "PRODUCT_SKU_EXISTS";
	static final String OPTIONS_EXIST = "PRODUCT_VARIANT_OPTIONS_EXIST";
	static final String LAST_VARIANT = "PRODUCT_LAST_VARIANT";

	private static final Sort BY_NAME = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
	private static final String OPTION_KEY_INDEX = "uq_product_variants_option_key";

	private final ProductRepository productRepository;
	private final ProductVariantRepository variantRepository;
	private final ProductMapper productMapper;
	private final VariantOptions variantOptions;
	private final Clock clock;
	private final ApplicationEventPublisher events;

	@Transactional(readOnly = true)
	public PageResponse<ProductSummaryResponse> search(ProductSearchRequest search) {
		Specification<Product> filter = Specification.allOf(Arrays.asList(
				ProductSpecifications.matchesKeyword(search.q()),
				ProductSpecifications.inCategory(search.category())));
		Page<Product> page = productRepository.findAll(filter,
				PageRequest.of(search.pageOrDefault(), search.sizeOrDefault(), BY_NAME));

		Map<Long, VariantStats> stats = statsOf(page.map(Product::getId).getContent());
		return PageResponse.of(page, p -> {
			VariantStats s = stats.get(p.getId());
			String imageUrl = ProductImageService.urlOf(p.getImageKey());
			return s == null ? productMapper.toSummary(p, imageUrl, 0, null, null)
					: productMapper.toSummary(p, imageUrl, s.getVariantCount(), s.getMinPrice(), s.getMaxPrice());
		});
	}

	@Transactional(readOnly = true)
	public ProductResponse get(Long id) {
		return toResponse(findProduct(id));
	}

	@Transactional
	public ProductResponse create(CreateProductRequest request) {
		List<String> skus = request.variants().stream().map(v -> normalizeSku(v.sku())).toList();
		checkSkusAvailable(skus);
		List<VariantOptions.Choice> choices = request.variants().stream()
				.map(v -> variantOptions.choose(request.category(), v.attributeValueIdsOrEmpty(), v.name(), Set.of()))
				.toList();
		checkChoicesDistinct(choices);

		Product product = new Product(request.name(), request.category(), request.description());
		product.updateSpecs(request.widthCm(), request.depthCm(), request.heightCm(), request.material(),
				request.warrantyMonths());
		productRepository.save(product);
		List<ProductVariant> variants = new ArrayList<>();
		for (int i = 0; i < skus.size(); i++) {
			variants.add(new ProductVariant(product.getId(), skus.get(i), request.variants().get(i).price(),
					choices.get(i)));
		}
		saveChecked(variants);
		return toResponse(product);
	}

	// Đổi loại thì biến thể phải khớp bộ thuộc tính của loại mới; tên ghép lại theo thứ tự của bộ mới
	@Transactional
	public ProductResponse update(Long id, UpdateProductRequest request) {
		Product product = findProduct(id);
		if (product.getCategory() != request.category()) {
			List<ProductVariant> variants = variantRepository.findByProductIdOrderByIdAsc(id);
			List<CategoryAttribute> set = variantOptions.setOf(request.category());
			variantOptions.checkFits(variants, set);
			variantOptions.refreshNames(variants, set);
		}
		product.updateDetails(request.name(), request.category(), request.description());
		product.updateSpecs(request.widthCm(), request.depthCm(), request.heightCm(), request.material(),
				request.warrantyMonths());
		return toResponse(product);
	}

	// Xóa mềm: đơn hàng, báo giá cũ vẫn trỏ được tới biến thể; SKU được dùng lại cho sản phẩm khác.
	// Module khác chặn được qua ProductVariantsRemoving (còn hàng, đang trong đơn chưa xong)
	@Transactional
	public void delete(Long id) {
		Product product = findProduct(id);
		Instant now = clock.instant();
		List<ProductVariant> variants = variantRepository.findByProductIdOrderByIdAsc(id);
		events.publishEvent(new ProductVariantsRemoving(variants.stream().map(ProductVariant::getId).toList()));
		variants.forEach(v -> v.softDelete(now));
		product.softDelete(now);
	}

	@Transactional(readOnly = true)
	public ProductVariantResponse getVariant(Long productId, Long variantId) {
		Product product = findProduct(productId);
		return toVariantResponses(product, List.of(findVariant(productId, variantId))).get(0);
	}

	@Transactional
	public ProductVariantResponse addVariant(Long productId, ProductVariantRequest request) {
		Product product = findProduct(productId);
		String sku = normalizeSku(request.sku());
		if (variantRepository.existsBySku(sku)) {
			throw skuExists(sku);
		}
		VariantOptions.Choice choice = variantOptions.choose(product.getCategory(), request.attributeValueIdsOrEmpty(),
				request.name(), Set.of());
		if (choice.key() != null && variantRepository.existsByProductIdAndOptionKey(productId, choice.key())) {
			throw optionsExist(choice.name());
		}
		ProductVariant variant = new ProductVariant(productId, sku, request.price(), choice);
		return toVariantResponses(product, saveChecked(List.of(variant))).get(0);
	}

	@Transactional
	public ProductVariantResponse updateVariant(Long productId, Long variantId, ProductVariantRequest request) {
		Product product = findProduct(productId);
		ProductVariant variant = findVariant(productId, variantId);
		String sku = normalizeSku(request.sku());
		if (variantRepository.existsBySkuAndIdNot(sku, variantId)) {
			throw skuExists(sku);
		}
		VariantOptions.Choice choice = variantOptions.choose(product.getCategory(), request.attributeValueIdsOrEmpty(),
				request.name(), variant.getOptions());
		if (choice.key() != null
				&& variantRepository.existsByProductIdAndOptionKeyAndIdNot(productId, choice.key(), variantId)) {
			throw optionsExist(choice.name());
		}
		variant.updateDetails(sku, request.price(), choice);
		return toVariantResponses(product, saveChecked(List.of(variant))).get(0);
	}

	@Transactional
	public void deleteVariant(Long productId, Long variantId) {
		productRepository.findWithLockById(productId).orElseThrow(ProductService::productNotFound);
		ProductVariant variant = findVariant(productId, variantId);
		if (variantRepository.countByProductId(productId) <= 1) {
			throw new BusinessException(HttpStatus.CONFLICT, LAST_VARIANT,
					"Sản phẩm phải còn ít nhất một biến thể. Muốn ngừng bán cả sản phẩm thì xóa sản phẩm.");
		}
		events.publishEvent(new ProductVariantsRemoving(List.of(variantId)));
		variant.softDelete(clock.instant());
	}

	// ----- Dành cho module khác (tồn kho, đơn hàng) -----

	// Biến thể còn bán (chưa xóa, sản phẩm chưa xóa)
	@Transactional(readOnly = true)
	public boolean isActiveVariant(Long variantId) {
		return variantRepository.findById(variantId)
				.map(v -> productRepository.existsById(v.getProductId()))
				.orElse(false);
	}

	// Biến thể đã xóa không có trong kết quả
	@Transactional(readOnly = true)
	public Map<Long, VariantSummary> getVariantSummaries(Collection<Long> variantIds) {
		if (variantIds.isEmpty()) {
			return Map.of();
		}
		List<ProductVariant> variants = variantRepository.findAllById(variantIds);
		Map<Long, String> productNames = productRepository
				.findAllById(variants.stream().map(ProductVariant::getProductId).collect(Collectors.toSet()))
				.stream().collect(Collectors.toMap(Product::getId, Product::getName));
		return variants.stream()
				.filter(v -> productNames.containsKey(v.getProductId()))
				.collect(Collectors.toMap(ProductVariant::getId, v -> new VariantSummary(v.getId(), v.getProductId(),
						productNames.get(v.getProductId()), v.getSku(), v.getName(), v.getPrice())));
	}

	// Id các biến thể còn bán có SKU hoặc tên sản phẩm chứa từ khóa
	@Transactional(readOnly = true)
	public List<Long> findVariantIds(String keyword) {
		String escaped = ProductSpecifications.escapeLike(keyword.trim());
		return variantRepository.findIdsByKeyword("%" + escaped.toUpperCase(Locale.ROOT) + "%",
				"%" + escaped.toLowerCase(Locale.ROOT) + "%");
	}

	private Product findProduct(Long id) {
		return productRepository.findById(id).orElseThrow(ProductService::productNotFound);
	}

	private ProductVariant findVariant(Long productId, Long variantId) {
		return variantRepository.findByIdAndProductId(variantId, productId)
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, VARIANT_NOT_FOUND,
						"Không tìm thấy biến thể sản phẩm."));
	}

	private Map<Long, VariantStats> statsOf(Collection<Long> productIds) {
		if (productIds.isEmpty()) {
			return Map.of();
		}
		return variantRepository.statsByProductIds(productIds).stream()
				.collect(Collectors.toMap(VariantStats::getProductId, Function.identity()));
	}

	// Trùng ngay trong request hoặc trùng biến thể đang bán đều báo cùng một lỗi, kèm SKU bị trùng
	private void checkSkusAvailable(List<String> skus) {
		Set<String> seen = new HashSet<>();
		for (String sku : skus) {
			if (!seen.add(sku)) {
				throw skuExists(sku);
			}
		}
		variantRepository.findBySkuIn(skus).stream().findFirst().ifPresent(v -> {
			throw skuExists(v.getSku());
		});
	}

	private static void checkChoicesDistinct(List<VariantOptions.Choice> choices) {
		Set<String> seen = new HashSet<>();
		for (VariantOptions.Choice choice : choices) {
			if (choice.key() != null && !seen.add(choice.key())) {
				throw optionsExist(choice.name());
			}
		}
	}

	// Unique index trong DB là chốt cuối khi hai request dùng cùng SKU hoặc cùng bộ giá trị một lúc
	private List<ProductVariant> saveChecked(List<ProductVariant> variants) {
		try {
			return variantRepository.saveAllAndFlush(variants);
		} catch (DataIntegrityViolationException e) {
			if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(OPTION_KEY_INDEX)) {
				throw new BusinessException(HttpStatus.CONFLICT, OPTIONS_EXIST,
						"Sản phẩm đã có biến thể với các giá trị thuộc tính này.");
			}
			throw new BusinessException(HttpStatus.CONFLICT, SKU_EXISTS, "SKU đã được dùng cho biến thể khác.");
		}
	}

	private ProductResponse toResponse(Product product) {
		List<ProductVariant> variants = variantRepository.findByProductIdOrderByIdAsc(product.getId());
		return productMapper.toResponse(product, ProductImageService.urlOf(product.getImageKey()),
				toVariantResponses(product, variants));
	}

	private List<ProductVariantResponse> toVariantResponses(Product product, List<ProductVariant> variants) {
		List<CategoryAttribute> set = variantOptions.setOf(product.getCategory());
		List<VariantOption> options = variants.stream().flatMap(v -> v.getOptions().stream()).toList();
		Map<Long, AttributeValue> values = variantOptions
				.valuesById(options.stream().map(VariantOption::getValueId).collect(Collectors.toSet()));
		Map<Long, String> attributeNames = variantOptions
				.attributeNamesById(options.stream().map(VariantOption::getAttributeId).collect(Collectors.toSet()));
		return variants.stream()
				.map(v -> new ProductVariantResponse(v.getId(), v.getSku(), v.getName(), v.getPrice(),
						variantOptions.describe(v.getOptions(), set, values, attributeNames),
						v.getCreatedAt(), v.getUpdatedAt()))
				.toList();
	}

	private static String normalizeSku(String raw) {
		return raw.trim().toUpperCase(Locale.ROOT);
	}

	static BusinessException productNotFound() {
		return new BusinessException(HttpStatus.NOT_FOUND, PRODUCT_NOT_FOUND, "Không tìm thấy sản phẩm.");
	}

	private static BusinessException skuExists(String sku) {
		return new BusinessException(HttpStatus.CONFLICT, SKU_EXISTS, "SKU " + sku + " đã được dùng cho biến thể khác.");
	}

	private static BusinessException optionsExist(String variantName) {
		return new BusinessException(HttpStatus.CONFLICT, OPTIONS_EXIST,
				"Sản phẩm đã có biến thể " + variantName + ".");
	}

}
