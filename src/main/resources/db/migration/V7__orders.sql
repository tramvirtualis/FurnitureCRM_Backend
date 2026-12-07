-- Đơn hàng bán lẻ. Đơn không bao giờ xóa, chỉ hủy.
-- Luồng: DRAFT → CONFIRMED (giữ hàng) → DELIVERED (xuất kho); hủy được khi chưa giao.

CREATE TABLE orders (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id    bigint        NOT NULL,
    -- Sale phụ trách đơn; quyết định ai thấy đơn
    owner_id       bigint        NOT NULL,
    status         varchar(20)   NOT NULL DEFAULT 'DRAFT',
    -- Tiền do backend tính: subtotal = tổng các dòng, total = subtotal - discount
    subtotal       numeric(15,0) NOT NULL,
    discount       numeric(15,0) NOT NULL DEFAULT 0,
    total          numeric(15,0) NOT NULL,
    note           varchar(1000),
    cancel_reason  varchar(500),
    created_by     bigint        NOT NULL,
    confirmed_at   timestamptz,
    delivered_at   timestamptz,
    cancelled_at   timestamptz,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT ck_orders_status CHECK (status IN ('DRAFT', 'CONFIRMED', 'DELIVERED', 'CANCELLED')),
    CONSTRAINT ck_orders_amounts CHECK (discount >= 0 AND discount <= subtotal AND total = subtotal - discount),
    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_orders_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_orders_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT
);

-- Đơn của một sale, mới nhất trước (cũng là index cho owner_id)
CREATE INDEX idx_orders_owner_created ON orders (owner_id, created_at DESC);
CREATE INDEX idx_orders_customer_id ON orders (customer_id);
CREATE INDEX idx_orders_created_by ON orders (created_by);
CREATE INDEX idx_orders_created ON orders (created_at DESC);

CREATE TABLE order_lines (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id      bigint        NOT NULL,
    variant_id    bigint        NOT NULL,
    -- Kho xuất hàng của dòng này
    warehouse_id  bigint        NOT NULL,
    -- Chụp lại lúc đặt để đơn cũ không đổi khi sửa sản phẩm, giá
    sku           varchar(50)   NOT NULL,
    product_name  varchar(200)  NOT NULL,
    variant_name  varchar(150)  NOT NULL,
    unit_price    numeric(15,0) NOT NULL,
    quantity      integer       NOT NULL,
    discount      numeric(15,0) NOT NULL DEFAULT 0,
    line_total    numeric(15,0) NOT NULL,
    CONSTRAINT ck_order_lines_quantity CHECK (quantity > 0),
    CONSTRAINT ck_order_lines_amounts CHECK (unit_price >= 0 AND discount >= 0
        AND discount <= unit_price * quantity AND line_total = unit_price * quantity - discount),
    -- Một biến thể ở một kho chỉ một dòng trong đơn (giữ hàng, xuất kho theo cặp này)
    CONSTRAINT uq_order_lines_variant_warehouse UNIQUE (order_id, variant_id, warehouse_id),
    CONSTRAINT fk_order_lines_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_lines_variant FOREIGN KEY (variant_id) REFERENCES product_variants (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_lines_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT
);

-- order_id đã có index qua uq_order_lines_variant_warehouse (cột đầu)
CREATE INDEX idx_order_lines_variant_id ON order_lines (variant_id);
CREATE INDEX idx_order_lines_warehouse_id ON order_lines (warehouse_id);

-- Thẻ kho: thêm loại SALE (xuất kho khi giao đơn) và nguồn phát sinh phiếu.
-- Unique theo nguồn để gọi lặp (retry, bấm hai lần) không trừ kho hai lần.
ALTER TABLE stock_movements DROP CONSTRAINT ck_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT ck_stock_movements_type CHECK (type IN
    ('RECEIPT', 'ISSUE', 'ADJUSTMENT', 'TRANSFER_OUT', 'TRANSFER_IN', 'REVERSAL', 'SALE'));

ALTER TABLE stock_movements
    ADD COLUMN source_type varchar(20),
    ADD COLUMN source_id   bigint;
ALTER TABLE stock_movements ADD CONSTRAINT ck_stock_movements_source
    CHECK ((source_type IS NULL) = (source_id IS NULL));
CREATE UNIQUE INDEX uq_stock_movements_source
    ON stock_movements (source_type, source_id, warehouse_id, variant_id) WHERE source_type IS NOT NULL;
