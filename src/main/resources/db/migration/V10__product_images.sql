-- Ảnh chính của sản phẩm. File nằm ở object storage (MinIO), DB chỉ giữ khóa của file.
-- null là chưa có ảnh. Xóa mềm sản phẩm vẫn giữ ảnh để đơn cũ hiện lại được.

ALTER TABLE products ADD COLUMN image_key varchar(200);
