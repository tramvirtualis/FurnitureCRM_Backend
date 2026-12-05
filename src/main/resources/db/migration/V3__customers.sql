-- Khách hàng dùng chung cho bán lẻ và dự án trọn gói.
-- Xóa mềm bằng deleted_at; số điện thoại chỉ cần duy nhất trong các khách chưa bị xóa.

CREATE TABLE customers (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name   varchar(150) NOT NULL,
    -- Đã chuẩn hóa về dạng 0xxxxxxxxx (10 số)
    phone       varchar(20)  NOT NULL,
    email       varchar(255),
    address     varchar(500),
    source      varchar(20)  NOT NULL,
    status      varchar(20)  NOT NULL DEFAULT 'LEAD',
    -- Sale phụ trách; null là khách chưa được chia
    owner_id    bigint,
    deleted_at  timestamptz,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_customers_source CHECK (source IN ('FACEBOOK', 'TIKTOK', 'WEBSITE', 'REFERRAL', 'SHOWROOM', 'OTHER')),
    CONSTRAINT ck_customers_status CHECK (status IN ('LEAD', 'CUSTOMER', 'INACTIVE')),
    CONSTRAINT fk_customers_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uq_customers_phone_active ON customers (phone) WHERE deleted_at IS NULL;

-- Danh sách khách của một sale, mới nhất trước (cũng là index cho khóa ngoại owner_id)
CREATE INDEX idx_customers_owner_created ON customers (owner_id, created_at DESC);

-- Danh sách toàn bộ khách (admin), mới nhất trước
CREATE INDEX idx_customers_created_active ON customers (created_at DESC) WHERE deleted_at IS NULL;
