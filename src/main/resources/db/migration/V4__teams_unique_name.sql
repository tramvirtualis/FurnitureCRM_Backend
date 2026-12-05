-- Tên nhóm không trùng nhau (không phân biệt hoa thường)
CREATE UNIQUE INDEX uq_teams_name ON teams (lower(name));
