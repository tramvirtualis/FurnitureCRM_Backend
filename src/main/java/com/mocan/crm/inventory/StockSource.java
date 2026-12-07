package com.mocan.crm.inventory;

/**
 * Chứng từ làm phát sinh phiếu kho từ module khác, ví dụ {@code new StockSource("ORDER", orderId)}.
 * Mỗi cặp nguồn, kho, biến thể chỉ ghi được một phiếu, nên gọi lặp không trừ kho hai lần.
 */
public record StockSource(String type, long id) {
}
