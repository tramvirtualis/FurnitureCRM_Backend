/**
 * Hạ tầng dùng chung cho mọi tính năng: cấu hình, xử lý lỗi, entity gốc, lưu file (object storage).
 * Module mở (OPEN): các tính năng được dùng cả gói con config, error, entity, storage.
 */
@ApplicationModule(displayName = "Dùng chung", type = ApplicationModule.Type.OPEN)
package com.mocan.crm.common;

import org.springframework.modulith.ApplicationModule;
