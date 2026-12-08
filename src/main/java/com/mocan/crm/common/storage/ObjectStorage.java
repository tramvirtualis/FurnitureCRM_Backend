package com.mocan.crm.common.storage;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import lombok.RequiredArgsConstructor;

/**
 * Ghi, đọc, xóa file trong một bucket của object storage. Storage không nằm trong transaction DB,
 * nên nơi gọi tự dọn file thừa khi transaction rollback.
 * Bucket được tạo ở lần ghi đầu tiên.
 */
@Component
@RequiredArgsConstructor
public class ObjectStorage {

	private static final Set<String> MISSING = Set.of("NoSuchKey", "NoSuchBucket");

	private final MinioClient client;
	private final StorageProperties properties;
	private volatile boolean bucketReady;

	public void put(String key, InputStream content, long size, String contentType) {
		try {
			ensureBucket();
			client.putObject(PutObjectArgs.builder()
					.bucket(properties.bucket())
					.object(key)
					.stream(content, size, -1)
					.contentType(contentType)
					.build());
		} catch (MinioException | IOException | GeneralSecurityException e) {
			throw new StorageException("Không ghi được file " + key, e);
		}
	}

	// Không có file thì trả rỗng
	public Optional<StoredObject> get(String key) {
		try {
			GetObjectResponse response = client.getObject(GetObjectArgs.builder()
					.bucket(properties.bucket())
					.object(key)
					.build());
			String length = response.headers().get("Content-Length");
			return Optional.of(new StoredObject(response, length == null ? -1 : Long.parseLong(length)));
		} catch (ErrorResponseException e) {
			if (MISSING.contains(e.errorResponse().code())) {
				return Optional.empty();
			}
			throw new StorageException("Không đọc được file " + key, e);
		} catch (MinioException | IOException | GeneralSecurityException e) {
			throw new StorageException("Không đọc được file " + key, e);
		}
	}

	// Xóa file không tồn tại không báo lỗi
	public void delete(String key) {
		try {
			client.removeObject(RemoveObjectArgs.builder()
					.bucket(properties.bucket())
					.object(key)
					.build());
		} catch (MinioException | IOException | GeneralSecurityException e) {
			throw new StorageException("Không xóa được file " + key, e);
		}
	}

	private void ensureBucket() throws MinioException, IOException, GeneralSecurityException {
		if (bucketReady) {
			return;
		}
		String bucket = properties.bucket();
		if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
			try {
				client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
			} catch (ErrorResponseException e) {
				// Request khác vừa tạo xong cùng lúc
				if (!"BucketAlreadyOwnedByYou".equals(e.errorResponse().code())) {
					throw e;
				}
			}
		}
		bucketReady = true;
	}

}
