-- Nhóm bán hàng / thiết kế và người dùng hệ thống.
-- teams.manager_id và users.team_id trỏ vòng vào nhau nên tạo 2 bảng trước, thêm FK manager sau.

CREATE TABLE teams (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        varchar(150) NOT NULL,
    manager_id  bigint,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email          varchar(255) NOT NULL,
    password_hash  varchar(255) NOT NULL,
    full_name      varchar(150) NOT NULL,
    role           varchar(20)  NOT NULL,
    team_id        bigint,
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'MANAGER', 'SALE', 'DESIGNER')),
    CONSTRAINT fk_users_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE RESTRICT
);

ALTER TABLE teams
    ADD CONSTRAINT fk_teams_manager FOREIGN KEY (manager_id) REFERENCES users (id) ON DELETE RESTRICT;

CREATE INDEX idx_users_team_id ON users (team_id);
CREATE INDEX idx_teams_manager_id ON teams (manager_id);
