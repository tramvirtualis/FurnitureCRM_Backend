package com.mocan.crm.product;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.mocan.crm.product.ProductImageService.ProductImage;
import com.mocan.crm.product.dto.ProductResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@Tag(name = "Product images", description = "Ảnh chính của sản phẩm (ADMIN và MANAGER được đổi, ai cũng xem được)")
class ProductImageController {

	private static final String CAN_EDIT = "hasAnyRole('ADMIN', 'MANAGER')";
	// Tên file đổi mỗi lần đổi ảnh nên nội dung ở một đường dẫn không bao giờ đổi
	private static final CacheControl FOREVER = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

	private final ProductImageService imageService;

	@PutMapping(path = "/api/v1/products/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Tải lên hoặc thay ảnh chính của sản phẩm",
			description = "multipart/form-data, trường file. JPG, PNG hoặc WebP, tối đa 5 MB; định dạng nhận theo nội dung file. "
					+ "Trả về sản phẩm có imageUrl mới; ảnh cũ bị xóa.")
	@ApiResponse(responseCode = "200", description = "Đã lưu ảnh")
	@ApiResponse(responseCode = "400", description = "File rỗng (code IMAGE_REQUIRED)")
	@ApiResponse(responseCode = "404", description = "Không có hoặc đã xóa (code PRODUCT_NOT_FOUND)")
	@ApiResponse(responseCode = "413", description = "File quá 5 MB (code FILE_TOO_LARGE)")
	@ApiResponse(responseCode = "415", description = "Không phải ảnh JPG, PNG, WebP (code IMAGE_FORMAT_UNSUPPORTED)")
	ProductResponse replace(@PathVariable Long id, @RequestPart("file") MultipartFile file) throws IOException {
		try (InputStream content = file.getInputStream()) {
			return imageService.replaceImage(id, content, file.getSize());
		}
	}

	@DeleteMapping("/api/v1/products/{id}/image")
	@PreAuthorize(CAN_EDIT)
	@Operation(summary = "Gỡ ảnh chính của sản phẩm")
	@ApiResponse(responseCode = "200", description = "Đã gỡ; trả về sản phẩm có imageUrl null")
	@ApiResponse(responseCode = "404", description = "Không có hoặc đã xóa (code PRODUCT_NOT_FOUND)")
	ProductResponse remove(@PathVariable Long id) {
		return imageService.removeImage(id);
	}

	// Công khai vì thẻ <img> không gửi được token; tên file ngẫu nhiên nên không dò được ảnh khác
	@GetMapping("/api/v1/product-images/{fileName}")
	@SecurityRequirements
	@Operation(summary = "File ảnh sản phẩm", description = "Đường dẫn lấy từ imageUrl của sản phẩm. Không cần đăng nhập.")
	@ApiResponse(responseCode = "200", description = "Nội dung ảnh, cache 1 năm")
	@ApiResponse(responseCode = "404", description = "Không có ảnh này (code IMAGE_NOT_FOUND)")
	ResponseEntity<InputStreamResource> read(@PathVariable String fileName) {
		ProductImage image = imageService.read(fileName).orElseThrow(ProductImageService::imageNotFound);
		ResponseEntity.BodyBuilder response = ResponseEntity.ok()
				.cacheControl(FOREVER)
				.contentType(MediaType.parseMediaType(image.contentType()));
		if (image.file().size() >= 0) {
			response.contentLength(image.file().size());
		}
		return response.body(new InputStreamResource(image.file().content()));
	}

}
