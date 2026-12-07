package com.mocan.crm.product;

import java.util.List;

/**
 * Phát ra ngay trước khi xóa mềm biến thể, trong cùng transaction. Module khác (tồn kho, đơn hàng) nghe đồng bộ
 * và ném BusinessException để chặn, ví dụ khi biến thể còn hàng hoặc đang nằm trong đơn chưa xong.
 * Nhờ vậy module sản phẩm không phải phụ thuộc ngược vào các module đó.
 */
public record ProductVariantsRemoving(List<Long> variantIds) {
}
