-- Chi nhánh (cửa hàng) của công ty. Kho, nhóm, đơn hàng và dự án gắn với chi nhánh.
-- Dữ liệu có sẵn được gắn vào một chi nhánh mặc định; ADMIN đổi tên và chia lại sau.

CREATE TABLE stores (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Đã chuẩn hóa về chữ in hoa
    code           varchar(30)  NOT NULL,
    name           varchar(150) NOT NULL,
    address        varchar(500),
    phone          varchar(20),
    opening_hours  varchar(200),
    active         boolean      NOT NULL DEFAULT true,
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_stores_code UNIQUE (code)
);

INSERT INTO stores (code, name) VALUES ('MAIN', 'Chi nhánh chính');

-- Mỗi nhóm thuộc đúng một chi nhánh
ALTER TABLE teams ADD COLUMN store_id bigint;
UPDATE teams SET store_id = (SELECT id FROM stores WHERE code = 'MAIN');
ALTER TABLE teams
    ALTER COLUMN store_id SET NOT NULL,
    ADD CONSTRAINT fk_teams_store FOREIGN KEY (store_id) REFERENCES stores (id) ON DELETE RESTRICT;
CREATE INDEX idx_teams_store_id ON teams (store_id);

-- Kho tổng có thể không thuộc chi nhánh nào
ALTER TABLE warehouses
    ADD COLUMN store_id bigint,
    ADD CONSTRAINT fk_warehouses_store FOREIGN KEY (store_id) REFERENCES stores (id) ON DELETE RESTRICT;
UPDATE warehouses SET store_id = (SELECT id FROM stores WHERE code = 'MAIN');
CREATE INDEX idx_warehouses_store_id ON warehouses (store_id);

-- Đơn hàng và dự án ghi chi nhánh bán
ALTER TABLE orders ADD COLUMN store_id bigint;
UPDATE orders SET store_id = (SELECT id FROM stores WHERE code = 'MAIN');
ALTER TABLE orders
    ALTER COLUMN store_id SET NOT NULL,
    ADD CONSTRAINT fk_orders_store FOREIGN KEY (store_id) REFERENCES stores (id) ON DELETE RESTRICT;
CREATE INDEX idx_orders_store_id ON orders (store_id);

ALTER TABLE projects ADD COLUMN store_id bigint;
UPDATE projects SET store_id = (SELECT id FROM stores WHERE code = 'MAIN');
ALTER TABLE projects
    ALTER COLUMN store_id SET NOT NULL,
    ADD CONSTRAINT fk_projects_store FOREIGN KEY (store_id) REFERENCES stores (id) ON DELETE RESTRICT;
CREATE INDEX idx_projects_store_id ON projects (store_id);
