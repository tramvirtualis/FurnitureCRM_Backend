package com.mocan.crm.product;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.mocan.crm.common.error.BusinessException;
import com.mocan.crm.common.storage.ObjectStorage;
import com.mocan.crm.common.storage.StorageException;
import com.mocan.crm.common.storage.StoredObject;
import com.mocan.crm.product.dto.ProductResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Ảnh chính của sản phẩm, lưu ở object storage. Mỗi lần đổi ảnh là một file tên ngẫu nhiên mới,
 * nên đường dẫn ảnh không bao giờ đổi nội dung và trình duyệt cache được lâu.
 * Storage không rollback theo DB: commit thì xóa file cũ, rollback thì xóa file vừa ghi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductImageService {

	static final String URL_PREFIX = "/api/v1/product-images/";
	static final String IMAGE_REQUIRED = "IMAGE_REQUIRED";
	static final String IMAGE_FORMAT_UNSUPPORTED = "IMAGE_FORMAT_UNSUPPORTED";
	static final String IMAGE_NOT_FOUND = "IMAGE_NOT_FOUND";

	private static final String KEY_PREFIX = "products/";
	// Tên file công khai: <uuid>.<đuôi>; chặn mọi đường dẫn khác (../, thư mục con...)
	private static final Pattern FILE_NAME = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.([a-z]+)");

	private final ProductRepository productRepository;
	private final ProductService productService;
	private final ObjectStorage storage;

	/** Ảnh đọc từ storage kèm loại nội dung để trả cho trình duyệt. */
	record ProductImage(StoredObject file, String contentType) {
	}

	@Transactional
	public ProductResponse replaceImage(Long productId, InputStream content, long size) throws IOException {
		Product product = productRepository.findById(productId).orElseThrow(ProductService::productNotFound);
		if (size <= 0) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, IMAGE_REQUIRED, "Vui lòng chọn file ảnh.");
		}
		InputStream in = new BufferedInputStream(content);
		ImageFormat format = ImageFormat.detect(in)
				.orElseThrow(() -> new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, IMAGE_FORMAT_UNSUPPORTED,
						"Chỉ nhận ảnh JPG, PNG hoặc WebP."));

		String key = KEY_PREFIX + UUID.randomUUID() + "." + format.extension();
		storage.put(key, in, size, format.contentType());
		deleteAfterCompletion(product.getImageKey(), key);
		product.changeImage(key);
		return productService.get(productId);
	}

	@Transactional
	public ProductResponse removeImage(Long productId) {
		Product product = productRepository.findById(productId).orElseThrow(ProductService::productNotFound);
		deleteAfterCompletion(product.getImageKey(), null);
		product.changeImage(null);
		return productService.get(productId);
	}

	// Không kiểm tra sản phẩm còn hay đã xóa mềm: đơn cũ vẫn cần hiện ảnh
	Optional<ProductImage> read(String fileName) {
		Matcher matcher = FILE_NAME.matcher(fileName);
		if (!matcher.matches()) {
			return Optional.empty();
		}
		return ImageFormat.ofExtension(matcher.group(2))
				.flatMap(format -> storage.get(KEY_PREFIX + fileName)
						.map(file -> new ProductImage(file, format.contentType())));
	}

	static String urlOf(String imageKey) {
		return imageKey == null ? null : URL_PREFIX + imageKey.substring(KEY_PREFIX.length());
	}

	static BusinessException imageNotFound() {
		return new BusinessException(HttpStatus.NOT_FOUND, IMAGE_NOT_FOUND, "Không tìm thấy ảnh.");
	}

	private void deleteAfterCompletion(String onCommit, String onRollback) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				String key = status == STATUS_COMMITTED ? onCommit : onRollback;
				if (key != null) {
					deleteLeftover(key);
				}
			}
		});
	}

	// Transaction đã xong nên không làm hỏng request được nữa; chỉ còn một file thừa trong bucket
	private void deleteLeftover(String key) {
		try {
			storage.delete(key);
		} catch (StorageException e) {
			log.warn("Không xóa được file ảnh thừa {}, cần xóa tay trong bucket", key, e);
		}
	}

}
