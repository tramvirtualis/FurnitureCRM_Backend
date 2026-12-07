-- Tồn kho theo từng kho. Một biến thể có một dòng tồn ở mỗi kho từng có hàng.
-- Mọi thay đổi số đang có (on_hand) đều ghi một dòng thẻ kho; thẻ kho không bao giờ xóa hay sửa,
-- ghi nhầm thì ghi một phiếu đảo.

CREATE TABLE warehouses (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Đã chuẩn hóa về chữ in hoa
    code        varchar(30)  NOT NULL,
    name        varchar(150) NOT NULL,
    address     varchar(500),
    active      boolean      NOT NULL DEFAULT true,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_warehouses_code UNIQUE (code)
);

CREATE TABLE inventories (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    warehouse_id  bigint      NOT NULL,
    variant_id    bigint      NOT NULL,
    -- Số đang có trong kho
    on_hand       integer     NOT NULL DEFAULT 0,
    -- Số đã giữ cho đơn chưa giao; có thể bán = on_hand - reserved
    reserved      integer     NOT NULL DEFAULT 0,
    version       bigint      NOT NULL DEFAULT 0,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_inventories_warehouse_variant UNIQUE (warehouse_id, variant_id),
    CONSTRAINT ck_inventories_on_hand CHECK (on_hand >= 0),
    CONSTRAINT ck_inventories_reserved CHECK (reserved >= 0 AND reserved <= on_hand),
    CONSTRAINT fk_inventories_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_inventories_variant FOREIGN KEY (variant_id) REFERENCES product_variants (id) ON DELETE RESTRICT
);

-- warehouse_id đã có index qua uq_inventories_warehouse_variant (cột đầu)
CREATE INDEX idx_inventories_variant_id ON inventories (variant_id);

CREATE TABLE stock_movements (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    warehouse_id    bigint       NOT NULL,
    variant_id      bigint       NOT NULL,
    type            varchar(20)  NOT NULL,
    -- Số thay đổi của on_hand: dương là tăng, âm là giảm
    quantity        integer      NOT NULL,
    on_hand_after   integer      NOT NULL,
    note            varchar(500),
    -- Phiếu đảo trỏ tới phiếu bị đảo; mỗi phiếu chỉ đảo được một lần
    reversal_of_id  bigint,
    created_by      bigint       NOT NULL,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_stock_movements_type CHECK (type IN
        ('RECEIPT', 'ISSUE', 'ADJUSTMENT', 'TRANSFER_OUT', 'TRANSFER_IN', 'REVERSAL')),
    CONSTRAINT ck_stock_movements_quantity CHECK (quantity <> 0),
    CONSTRAINT ck_stock_movements_on_hand_after CHECK (on_hand_after >= 0),
    CONSTRAINT uq_stock_movements_reversal_of UNIQUE (reversal_of_id),
    CONSTRAINT fk_stock_movements_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_variant FOREIGN KEY (variant_id) REFERENCES product_variants (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_reversal_of FOREIGN KEY (reversal_of_id) REFERENCES stock_movements (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT
);

-- Thẻ kho của một biến thể tại một kho, mới nhất trước (cũng là index cho warehouse_id)
CREATE INDEX idx_stock_movements_warehouse_variant_created
    ON stock_movements (warehouse_id, variant_id, created_at DESC);
CREATE INDEX idx_stock_movements_variant_id ON stock_movements (variant_id);
CREATE INDEX idx_stock_movements_created_by ON stock_movements (created_by);
