-- Phiếu thu, phiếu hoàn tiền và phiếu đảo cho đơn hàng (sau này cả hợp đồng dự án).
-- Không bao giờ xóa hay sửa phiếu: ghi sai thì thêm phiếu VOID trỏ về phiếu gốc.
-- Số đã thu = thu - hoàn, bỏ qua các phiếu đã bị đảo.

CREATE TABLE payments (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Chứng từ được thanh toán: ORDER (đơn bán lẻ); sau thêm CONTRACT
    source_type      varchar(20)   NOT NULL,
    source_id        bigint        NOT NULL,
    type             varchar(20)   NOT NULL,
    -- Phiếu VOID không có hình thức thanh toán
    method           varchar(20),
    -- Luôn dương; dấu suy ra từ type
    amount           numeric(15,0) NOT NULL,
    -- Lúc khách trả tiền thật sự, có thể trước lúc nhập phiếu
    paid_at          timestamptz   NOT NULL,
    reference        varchar(100),
    note             varchar(500),
    -- Phiếu VOID: phiếu gốc bị đảo; mỗi phiếu chỉ bị đảo một lần
    reversal_of_id   bigint,
    -- Chống bấm lưu hai lần: cùng người gửi cùng khóa thì trả lại phiếu đã tạo
    idempotency_key  varchar(100),
    created_by       bigint        NOT NULL,
    created_at       timestamptz   NOT NULL DEFAULT now(),
    updated_at       timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT ck_payments_source_type CHECK (source_type IN ('ORDER')),
    CONSTRAINT ck_payments_type CHECK (type IN ('RECEIPT', 'REFUND', 'VOID')),
    CONSTRAINT ck_payments_method CHECK (method IN ('CASH', 'BANK_TRANSFER', 'CARD')),
    CONSTRAINT ck_payments_amount CHECK (amount > 0),
    -- VOID phải trỏ về phiếu gốc và không có hình thức; phiếu khác thì ngược lại
    CONSTRAINT ck_payments_void CHECK (
        (type = 'VOID' AND reversal_of_id IS NOT NULL AND method IS NULL)
        OR (type <> 'VOID' AND reversal_of_id IS NULL AND method IS NOT NULL)),
    CONSTRAINT uq_payments_reversal_of UNIQUE (reversal_of_id),
    CONSTRAINT fk_payments_reversal_of FOREIGN KEY (reversal_of_id) REFERENCES payments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payments_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT
);

-- Mọi phiếu của một chứng từ theo thứ tự nhập
CREATE INDEX idx_payments_source ON payments (source_type, source_id, id);
CREATE INDEX idx_payments_created_by ON payments (created_by);
CREATE UNIQUE INDEX uq_payments_idempotency ON payments (created_by, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
