-- Quy trình dự án v2: loại dự án (chỉ thiết kế / thiết kế và thi công), nghiệm thu trước bàn giao,
-- mốc duyệt thiết kế (2D, 3D, hồ sơ kỹ thuật) và hạn bảo hành sau bàn giao.

-- Dự án có sẵn đều là thiết kế và thi công
ALTER TABLE projects ADD COLUMN type varchar(20) NOT NULL DEFAULT 'DESIGN_AND_BUILD';
ALTER TABLE projects ALTER COLUMN type DROP DEFAULT;
ALTER TABLE projects ADD CONSTRAINT ck_projects_type CHECK (type IN ('DESIGN_ONLY', 'DESIGN_AND_BUILD'));

ALTER TABLE projects DROP CONSTRAINT ck_projects_stage;
ALTER TABLE projects ADD CONSTRAINT ck_projects_stage CHECK (stage IN ('SURVEY', 'DESIGN', 'DESIGN_DELIVERED',
    'QUOTATION', 'CONTRACT', 'PRODUCTION', 'INSTALLATION', 'ACCEPTANCE', 'HANDOVER', 'CANCELLED'));
-- Mỗi loại chỉ đi qua các giai đoạn của nó
ALTER TABLE projects ADD CONSTRAINT ck_projects_type_stage CHECK (
    (type = 'DESIGN_ONLY' AND stage IN ('SURVEY', 'DESIGN', 'DESIGN_DELIVERED', 'CANCELLED'))
    OR (type = 'DESIGN_AND_BUILD' AND stage <> 'DESIGN_DELIVERED'));

-- Hạn bảo hành có khi và chỉ khi đã bàn giao thi công; dự án đã bàn giao trước đây tính 12 tháng từ ngày bàn giao
ALTER TABLE projects ADD COLUMN warranty_until date;
UPDATE projects SET warranty_until = ((stage_entered_at AT TIME ZONE 'Asia/Ho_Chi_Minh') + interval '12 months')::date
WHERE stage = 'HANDOVER';
ALTER TABLE projects ADD CONSTRAINT ck_projects_warranty CHECK ((stage = 'HANDOVER') = (warranty_until IS NOT NULL));

CREATE INDEX idx_projects_type_stage_entered ON projects (type, stage, stage_entered_at);

-- Nhật ký duyệt thiết kế: mỗi lần khách duyệt hoặc yêu cầu sửa một mốc. Chỉ thêm, không sửa, không xóa;
-- trạng thái của mốc là lần ghi gần nhất
CREATE TABLE project_milestone_events (
    id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id  bigint       NOT NULL,
    milestone   varchar(30)  NOT NULL,
    type        varchar(20)  NOT NULL,
    note        varchar(500),
    created_by  bigint       NOT NULL,
    created_at  timestamptz  NOT NULL,
    CONSTRAINT fk_project_milestone_events_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_milestone_events_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_project_milestone_events_milestone CHECK (milestone IN ('LAYOUT_2D', 'RENDER_3D', 'TECHNICAL_DRAWINGS')),
    CONSTRAINT ck_project_milestone_events_type CHECK (type IN ('APPROVED', 'REVISION')),
    -- Yêu cầu sửa phải ghi sửa gì
    CONSTRAINT ck_project_milestone_events_note CHECK (type <> 'REVISION' OR note IS NOT NULL)
);

CREATE INDEX idx_project_milestone_events_project ON project_milestone_events (project_id, id);
CREATE INDEX idx_project_milestone_events_created_by ON project_milestone_events (created_by);
