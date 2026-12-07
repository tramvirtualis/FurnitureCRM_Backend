-- Thuộc tính sản phẩm dùng chung (Màu, Kích thước, Chất liệu bọc...) thay cho quy ước gõ trong tên biến thể.
-- Mỗi loại sản phẩm có một bộ thuộc tính riêng; biến thể chọn một giá trị cho mỗi thuộc tính trong bộ,
-- tên biến thể được ghép từ các giá trị theo thứ tự của bộ.

CREATE TABLE product_attributes (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        varchar(60)  NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_product_attributes_name ON product_attributes (lower(name));

CREATE TABLE product_attribute_values (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    attribute_id  bigint       NOT NULL,
    value         varchar(60)  NOT NULL,
    -- Thứ tự hiện trong ô chọn (ví dụ kích thước từ nhỏ đến lớn)
    position      integer      NOT NULL,
    -- Giá trị đã có biến thể dùng thì không xóa được, chỉ ngừng dùng cho biến thể mới
    active        boolean      NOT NULL DEFAULT true,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT fk_product_attribute_values_attribute FOREIGN KEY (attribute_id)
        REFERENCES product_attributes (id) ON DELETE RESTRICT,
    -- Cho product_variant_options kiểm tra giá trị đúng là của thuộc tính đó
    CONSTRAINT uq_product_attribute_values_id_attribute UNIQUE (id, attribute_id)
);

CREATE UNIQUE INDEX uq_product_attribute_values_value ON product_attribute_values (attribute_id, lower(value));

CREATE TABLE category_attributes (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category      varchar(20)  NOT NULL,
    attribute_id  bigint       NOT NULL,
    position      integer      NOT NULL,
    -- Biến thể bắt buộc chọn giá trị cho thuộc tính này
    required      boolean      NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_category_attributes_category CHECK (category IN
        ('SOFA', 'TABLE', 'CHAIR', 'BED', 'WARDROBE', 'CABINET', 'SHELF', 'DECOR', 'OTHER')),
    CONSTRAINT uq_category_attributes UNIQUE (category, attribute_id),
    CONSTRAINT fk_category_attributes_attribute FOREIGN KEY (attribute_id)
        REFERENCES product_attributes (id) ON DELETE RESTRICT
);

CREATE INDEX idx_category_attributes_attribute_id ON category_attributes (attribute_id);

CREATE TABLE product_variant_options (
    variant_id    bigint  NOT NULL,
    attribute_id  bigint  NOT NULL,
    value_id      bigint  NOT NULL,
    CONSTRAINT pk_product_variant_options PRIMARY KEY (variant_id, attribute_id),
    CONSTRAINT fk_product_variant_options_variant FOREIGN KEY (variant_id)
        REFERENCES product_variants (id) ON DELETE RESTRICT,
    CONSTRAINT fk_product_variant_options_value FOREIGN KEY (value_id, attribute_id)
        REFERENCES product_attribute_values (id, attribute_id) ON DELETE RESTRICT
);

CREATE INDEX idx_product_variant_options_value_id ON product_variant_options (value_id, attribute_id);
CREATE INDEX idx_product_variant_options_attribute_id ON product_variant_options (attribute_id);

-- Id các giá trị đã chọn, sắp tăng dần, nối bằng '-'; null khi biến thể không có thuộc tính (tên gõ tự do).
-- Hai biến thể còn bán của cùng sản phẩm không được trùng bộ giá trị
ALTER TABLE product_variants ADD COLUMN option_key varchar(200);
CREATE UNIQUE INDEX uq_product_variants_option_key ON product_variants (product_id, option_key)
    WHERE deleted_at IS NULL AND option_key IS NOT NULL;

-- Thông số cố định của sản phẩm, không đổi theo biến thể
ALTER TABLE products
    ADD COLUMN width_cm        integer,
    ADD COLUMN depth_cm        integer,
    ADD COLUMN height_cm       integer,
    ADD COLUMN material        varchar(200),
    ADD COLUMN warranty_months integer,
    ADD CONSTRAINT ck_products_dimensions CHECK (width_cm > 0 AND depth_cm > 0 AND height_cm > 0),
    ADD CONSTRAINT ck_products_warranty CHECK (warranty_months >= 0);

-- ----- Dữ liệu ban đầu -----

INSERT INTO product_attributes (name) VALUES ('Màu'), ('Kích thước'), ('Chất liệu bọc'), ('Mặt bàn');

INSERT INTO product_attribute_values (attribute_id, value, position)
SELECT a.id, v.value, v.position
FROM (VALUES
    ('Chất liệu bọc', 'Vải bố', 1),
    ('Chất liệu bọc', 'Vải nhung', 2),
    ('Chất liệu bọc', 'Da PU', 3),
    ('Chất liệu bọc', 'Da thật', 4),
    ('Mặt bàn', 'Gỗ sồi', 1),
    ('Mặt bàn', 'Gỗ óc chó', 2),
    ('Mặt bàn', 'Đá ceramic', 3),
    ('Mặt bàn', 'Kính cường lực', 4)
) AS v (attribute, value, position)
JOIN product_attributes a ON a.name = v.attribute;

-- Loại "Khác" không có bộ thuộc tính: biến thể vẫn gõ tên tự do
INSERT INTO category_attributes (category, attribute_id, position, required)
SELECT c.category, a.id, c.position, c.required
FROM (VALUES
    ('SOFA', 'Màu', 1, true), ('SOFA', 'Kích thước', 2, true), ('SOFA', 'Chất liệu bọc', 3, false),
    ('TABLE', 'Màu', 1, true), ('TABLE', 'Kích thước', 2, true), ('TABLE', 'Mặt bàn', 3, false),
    ('CHAIR', 'Màu', 1, true), ('CHAIR', 'Kích thước', 2, true), ('CHAIR', 'Chất liệu bọc', 3, false),
    ('BED', 'Màu', 1, true), ('BED', 'Kích thước', 2, true), ('BED', 'Chất liệu bọc', 3, false),
    ('WARDROBE', 'Màu', 1, true), ('WARDROBE', 'Kích thước', 2, true),
    ('CABINET', 'Màu', 1, true), ('CABINET', 'Kích thước', 2, true),
    ('SHELF', 'Màu', 1, true), ('SHELF', 'Kích thước', 2, true),
    ('DECOR', 'Màu', 1, true), ('DECOR', 'Kích thước', 2, true)
) AS c (category, attribute, position, required)
JOIN product_attributes a ON a.name = c.attribute;

-- ----- Tách tên biến thể cũ theo quy ước "Màu, Kích thước" -----
-- Phần trước dấu phẩy đầu tiên là màu, phần còn lại là kích thước; thiếu phần nào thì ghi "Tiêu chuẩn"

CREATE TEMPORARY TABLE variant_name_parts AS
SELECT v.id AS variant_id,
       v.product_id,
       left(COALESCE(NULLIF(btrim(split_part(v.name, ',', 1)), ''), 'Tiêu chuẩn'), 60) AS color,
       left(COALESCE(CASE WHEN strpos(v.name, ',') > 0
                          THEN NULLIF(btrim(substr(v.name, strpos(v.name, ',') + 1)), '') END,
                     'Tiêu chuẩn'), 60) AS size
FROM product_variants v
JOIN products p ON p.id = v.product_id
WHERE v.deleted_at IS NULL AND p.deleted_at IS NULL AND p.category <> 'OTHER';

-- Giá trị chỉ khác hoa thường gộp làm một; thứ tự theo biến thể dùng nó sớm nhất
INSERT INTO product_attribute_values (attribute_id, value, position)
SELECT a.id, x.value, row_number() OVER (ORDER BY x.first_variant)
FROM (SELECT min(color) AS value, min(variant_id) AS first_variant FROM variant_name_parts GROUP BY lower(color)) x
JOIN product_attributes a ON a.name = 'Màu';

INSERT INTO product_attribute_values (attribute_id, value, position)
SELECT a.id, x.value, row_number() OVER (ORDER BY x.first_variant)
FROM (SELECT min(size) AS value, min(variant_id) AS first_variant FROM variant_name_parts GROUP BY lower(size)) x
JOIN product_attributes a ON a.name = 'Kích thước';

INSERT INTO product_variant_options (variant_id, attribute_id, value_id)
SELECT p.variant_id, v.attribute_id, v.id
FROM variant_name_parts p
JOIN product_attributes a ON a.name = 'Màu'
JOIN product_attribute_values v ON v.attribute_id = a.id AND lower(v.value) = lower(p.color);

INSERT INTO product_variant_options (variant_id, attribute_id, value_id)
SELECT p.variant_id, v.attribute_id, v.id
FROM variant_name_parts p
JOIN product_attributes a ON a.name = 'Kích thước'
JOIN product_attribute_values v ON v.attribute_id = a.id AND lower(v.value) = lower(p.size);

-- Tên ghép lại từ giá trị đã gộp. Nếu hai biến thể cũ của cùng sản phẩm tách ra trùng nhau thì
-- biến thể sau không nhận option_key (không vi phạm unique), sửa lại biến thể đó sẽ bị báo trùng
WITH keyed AS (
    SELECT o.variant_id,
           string_agg(o.value_id::text, '-' ORDER BY o.value_id) AS option_key,
           max(CASE WHEN a.name = 'Màu' THEN v.value END) || ', '
               || max(CASE WHEN a.name = 'Kích thước' THEN v.value END) AS name
    FROM product_variant_options o
    JOIN product_attribute_values v ON v.id = o.value_id
    JOIN product_attributes a ON a.id = o.attribute_id
    GROUP BY o.variant_id
), ranked AS (
    SELECT k.*, row_number() OVER (PARTITION BY pv.product_id, k.option_key ORDER BY k.variant_id) AS n
    FROM keyed k
    JOIN product_variants pv ON pv.id = k.variant_id
)
UPDATE product_variants pv
SET name = r.name,
    option_key = CASE WHEN r.n = 1 THEN r.option_key END
FROM ranked r
WHERE pv.id = r.variant_id;

DROP TABLE variant_name_parts;
