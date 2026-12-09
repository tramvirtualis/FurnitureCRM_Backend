-- Lịch sử trạng thái khách: một dòng khi tạo khách (from_status NULL) và mỗi lần đổi trạng thái.
-- Dùng để đo chuyển đổi (tiềm năng → đã mua) theo thời gian. Không điền ngược cho khách có sẵn:
-- không biết họ đã chuyển trạng thái lúc nào, ghi đoán sẽ làm số liệu sai.

CREATE TABLE customer_status_changes (
    id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id bigint       NOT NULL,
    from_status varchar(20),
    to_status   varchar(20)  NOT NULL,
    changed_by  bigint       NOT NULL,
    changed_at  timestamptz  NOT NULL,
    CONSTRAINT fk_customer_status_changes_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_customer_status_changes_changed_by FOREIGN KEY (changed_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_customer_status_changes_from CHECK (from_status IN ('LEAD', 'CUSTOMER', 'INACTIVE')),
    CONSTRAINT ck_customer_status_changes_to CHECK (to_status IN ('LEAD', 'CUSTOMER', 'INACTIVE')),
    CONSTRAINT ck_customer_status_changes_changed CHECK (from_status IS DISTINCT FROM to_status)
);

CREATE INDEX idx_customer_status_changes_customer ON customer_status_changes (customer_id, id);
CREATE INDEX idx_customer_status_changes_changed_by ON customer_status_changes (changed_by);
-- Báo cáo đếm theo trạng thái đích và khoảng thời gian
CREATE INDEX idx_customer_status_changes_to_at ON customer_status_changes (to_status, changed_at);
