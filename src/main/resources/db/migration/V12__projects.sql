-- Dự án nội thất trọn gói đi qua các giai đoạn: khảo sát → thiết kế → báo giá → hợp đồng → sản xuất
-- → lắp đặt → bàn giao; hủy được ở bất kỳ giai đoạn nào trước bàn giao. Bàn giao và hủy là trạng thái cuối.
-- Lịch sử chuyển giai đoạn ghi ngay từ lúc tạo để đo được thời gian ở mỗi giai đoạn.

CREATE TABLE projects (
    id                     bigint         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name                   varchar(200)   NOT NULL,
    customer_id            bigint         NOT NULL,
    owner_id               bigint         NOT NULL,
    designer_id            bigint,
    stage                  varchar(20)    NOT NULL DEFAULT 'SURVEY',
    stage_entered_at       timestamptz    NOT NULL,
    address                varchar(500),
    budget                 numeric(15, 0),
    expected_handover_date date,
    description            varchar(2000),
    cancel_reason          varchar(500),
    created_by             bigint         NOT NULL,
    created_at             timestamptz    NOT NULL DEFAULT now(),
    updated_at             timestamptz    NOT NULL DEFAULT now(),
    CONSTRAINT fk_projects_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_projects_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_projects_designer FOREIGN KEY (designer_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_projects_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_projects_stage CHECK (stage IN ('SURVEY', 'DESIGN', 'QUOTATION', 'CONTRACT', 'PRODUCTION',
                                                  'INSTALLATION', 'HANDOVER', 'CANCELLED')),
    CONSTRAINT ck_projects_budget CHECK (budget IS NULL OR budget >= 0),
    CONSTRAINT ck_projects_cancel_reason CHECK ((stage = 'CANCELLED') = (cancel_reason IS NOT NULL))
);

CREATE INDEX idx_projects_customer ON projects (customer_id);
CREATE INDEX idx_projects_owner ON projects (owner_id);
CREATE INDEX idx_projects_designer ON projects (designer_id);
CREATE INDEX idx_projects_created_by ON projects (created_by);
-- Bảng kéo thả: dự án theo giai đoạn, nằm lâu nhất trước
CREATE INDEX idx_projects_stage_entered ON projects (stage, stage_entered_at);

CREATE TABLE project_stage_changes (
    id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id  bigint       NOT NULL,
    from_stage  varchar(20),
    to_stage    varchar(20)  NOT NULL,
    note        varchar(500),
    changed_by  bigint       NOT NULL,
    changed_at  timestamptz  NOT NULL,
    CONSTRAINT fk_project_stage_changes_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_stage_changes_changed_by FOREIGN KEY (changed_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_project_stage_changes_changed CHECK (from_stage IS DISTINCT FROM to_stage)
);

CREATE INDEX idx_project_stage_changes_project ON project_stage_changes (project_id, id);
CREATE INDEX idx_project_stage_changes_changed_by ON project_stage_changes (changed_by);
CREATE INDEX idx_project_stage_changes_to_at ON project_stage_changes (to_stage, changed_at);
