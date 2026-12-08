package com.mocan.crm.common.storage;

/**
 * Lỗi hạ tầng khi đọc ghi object storage (mất kết nối, sai khóa truy cập...). Rơi vào lỗi 500 chung.
 */
public class StorageException extends RuntimeException {

	StorageException(String message, Throwable cause) {
		super(message, cause);
	}

}
