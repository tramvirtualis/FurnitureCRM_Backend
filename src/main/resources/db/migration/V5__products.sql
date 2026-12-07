-- Sản phẩm và biến thể. Khách mua theo biến thể (màu, kích thước...), mỗi biến thể có SKU và giá riêng.
-- Xóa mềm bằng deleted_at; SKU chỉ cần duy nhất trong các biến thể chưa bị xóa.

CREATE TABLE products (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name         varchar(200)  NOT NULL,
    category     varchar(20)   NOT NULL,
    description  varchar(2000),
    deleted_at   timestamptz,
    created_at   timestamptz   NOT NULL DEFAULT now(),
    updated_at   timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT ck_products_category CHECK (category IN
        ('SOFA', 'TABLE', 'CHAIR', 'BED', 'WARDROBE', 'CABINET', 'SHELF', 'DECOR', 'OTHER'))
);

-- Danh mục sắp theo tên
CREATE INDEX idx_products_name_active ON products (name, id) WHERE deleted_at IS NULL;

CREATE TABLE product_variants (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id  bigint        NOT NULL,
    -- Đã chuẩn hóa về chữ in hoa
    sku         varchar(50)   NOT NULL,
    name        varchar(150)  NOT NULL,
    price       numeric(15,0) NOT NULL,
    deleted_at  timestamptz,
    created_at  timestamptz   NOT NULL DEFAULT now(),
    updated_at  timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT ck_product_variants_price CHECK (price >= 0),
    CONSTRAINT fk_product_variants_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uq_product_variants_sku_active ON product_variants (sku) WHERE deleted_at IS NULL;
CREATE INDEX idx_product_variants_product_id ON product_variants (product_id);
