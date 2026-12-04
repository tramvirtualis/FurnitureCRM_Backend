# Furniture CRM · Backend

CRM cho công ty nội thất với hai mảng: bán lẻ sản phẩm có sẵn và làm nội thất trọn gói theo dự án.
Repo này là backend REST (`/api/v1`), dùng chung khách hàng, sản phẩm và tích điểm cho cả hai mảng.

Frontend: [FurnitureCRM_Frontend](https://github.com/tramvirtualis/FurnitureCRM_Frontend)

## Stack

- Java 17, Spring Boot 3.5, Maven (có Maven Wrapper)
- PostgreSQL 16 + Flyway, Spring Data JPA, MapStruct, Lombok
- Redis (cache), OpenSearch (tìm kiếm), MinIO (lưu file)
- Spring Security, springdoc-openapi (Swagger UI)
- Spring Modulith: kiểm tra ranh giới giữa các module, sinh sơ đồ module
- Test: JUnit 5, Testcontainers, RestAssured

## Chạy local

Cần JDK 17 và Docker.

```bash
# 1. Hạ tầng: PostgreSQL, Redis, OpenSearch, MinIO
cp .env.example .env          # sửa nếu cần
docker compose up -d

# 2. Backend
./mvnw spring-boot:run    # tự dùng profile local
```

Backend đọc thẳng file `.env` (cùng file docker compose dùng): database lấy từ các biến `POSTGRES_*`,
cổng chạy lấy từ `SERVER_PORT` (mặc định 8080). Không cần đặt thêm biến môi trường nào.

- Health: http://localhost:8080/actuator/health
- Swagger UI: http://localhost:8080/swagger-ui.html

Profile `local` tự tạo tài khoản ADMIN đầu tiên khi bảng `users` còn trống:
`admin@mocan.local` / `Admin@12345` (đổi bằng `APP_BOOTSTRAP_ADMIN_EMAIL`, `APP_BOOTSTRAP_ADMIN_PASSWORD`).
Gọi `POST /api/v1/auth/login` lấy `accessToken`, rồi bấm **Authorize** trên Swagger UI và dán token vào.

Chạy toàn bộ build và test (Testcontainers tự bật PostgreSQL, Redis, cần Docker đang chạy):

```bash
./mvnw verify
```

## Demo

_Chưa có._

## Kiến trúc

_Chưa có._ Xem thêm thư mục [docs/](docs/).

Sơ đồ module (PlantUML) được sinh tự động mỗi lần chạy test, ở `target/spring-modulith-docs/`.

## Số liệu hiệu năng

_Chưa có._
