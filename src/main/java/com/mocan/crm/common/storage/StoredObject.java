package com.mocan.crm.common.storage;

import java.io.InputStream;

/**
 * Nội dung một file đọc từ storage. Người nhận phải đóng {@code content}.
 */
public record StoredObject(InputStream content, long size) {
}
