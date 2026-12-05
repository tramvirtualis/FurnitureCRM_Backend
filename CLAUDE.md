# CLAUDE.md · furniture-crm-backend

Quy ước cho mọi agent và người làm việc trong repo này. Đọc hết trước khi sửa code.
Khi có mâu thuẫn giữa file này và yêu cầu trong một task, hỏi lại thay vì tự chọn.

## 1. Project là gì

Backend CRM cho một công ty nội thất có 2 mảng:
- **Bán lẻ**: khách mua sản phẩm có sẵn (sofa, bàn, giường...) tại showroom hoặc online.
- **Dự án trọn gói**: khảo sát → thiết kế → báo giá → hợp đồng → sản xuất → lắp đặt → bàn giao.

Hai mảng dùng chung khách hàng, sản phẩm, loyalty. Vai trò: ADMIN, MANAGER, SALE, DESIGNER.
Frontend ở repo riêng `furniture-crm-frontend`, gọi backend qua REST `/api/v1`.

## 2. Lệnh thường dùng

```bash
docker compose up -d                                       # hạ tầng local (PostgreSQL, Redis, OpenSearch, MinIO)
./mvnw verify                                              # build + toàn bộ test (cần Docker cho Testcontainers)
./mvnw spring-boot:run                                     # chạy app (tự dùng profile local) với hạ tầng từ docker compose
./mvnw spring-boot:test-run                                # chạy app với PostgreSQL/Redis từ Testcontainers
```

Trước khi báo "xong", `./mvnw verify` phải xanh.

## 3. Cấu trúc mỗi tính năng

Chia package theo **tính năng**, không theo tầng:

```
com.mocan.crm.<feature>/
  <Feature>Controller.java      chỉ nhận request, validate, gọi service, trả DTO
  <Feature>Service.java         nghiệp vụ, đặt @Transactional ở đây
  <Feature>Repository.java      Spring Data JPA
  <Feature>.java                entity, kế thừa common.entity.BaseEntity
  dto/                          <Feature>Request, <Feature>Response (Java record)
  <Feature>Mapper.java          MapStruct
```

- Code dùng chung để ở `common/` (config, error, entity).
- Một tính năng **không gọi thẳng repository của tính năng khác**; gọi qua service của nó.

### Ranh giới module (Spring Modulith)

- Mỗi gói con trực tiếp của `com.mocan.crm` là một module. `common` là module mở (OPEN), ai cũng dùng được.
- Module khác chỉ được dùng các lớp **public ở gói gốc** của module (ví dụ `customer.CustomerService`).
  Mọi gói con mặc định là nội bộ. Riêng `dto/` cần cho module khác dùng thì thêm
  `dto/package-info.java` có `@NamedInterface("dto")`.
- Để luật "không gọi repository của tính năng khác" được kiểm tra tự động: để **Repository, entity, Mapper
  ở mức package-private** (bỏ `public`), chỉ Service và DTO là public.
- Không tạo vòng phụ thuộc giữa module (A gọi B và B gọi A). Cần báo ngược thì phát sự kiện
  (`ApplicationEventPublisher`) thay vì gọi trực tiếp.
- Module mới: tạo gói + `package-info.java` có `@ApplicationModule(displayName = "...")`.
- `ModularityTests` chạy trong `./mvnw verify`: fail khi vi phạm ranh giới; đồng thời sinh sơ đồ PlantUML vào
  `target/spring-modulith-docs/` (`components.puml` toàn hệ thống, `module-<ten>.puml` từng module).

## 4. Quy tắc code

- Inject qua **constructor** (`@RequiredArgsConstructor`). Không `@Autowired` trên field.
- **Không trả entity ra API.** Luôn map sang DTO.
- Validate input bằng Jakarta Validation (`@Valid`, `@NotBlank`, `@Positive`...) ở controller.
- `@Transactional` chỉ đặt ở service. Hàm chỉ đọc dùng `@Transactional(readOnly = true)`.
- Cấu hình đọc qua `@ConfigurationProperties` (record), không rải `@Value`.
- Không dùng `Optional` làm tham số hay field; chỉ dùng làm kiểu trả về.
- **Không nuốt exception.** Lỗi nghiệp vụ ném `BusinessException` (hoặc lớp con) có `code` rõ nghĩa.
- Không để `System.out.println`, code comment-out, hay TODO không có lý do.
- Tra Map theo id có thể null (ownerId, teamId...) thì kiểm tra null trước: `Map.of()` ném NullPointerException
  khi `get(null)`. Lỗi này đã gây 500 hai lần khi danh sách có bản ghi chưa có người phụ trách / chưa có nhóm.

## 5. Tiền, thời gian, trạng thái

- Tiền: `BigDecimal` trong Java, `numeric(15,0)` trong DB (VND không có số lẻ).
  Không dùng `double`/`float` cho tiền. **Mọi tổng tiền tính ở backend**, không tin số từ client.
- Thời gian: `Instant` trong Java, `timestamptz` trong DB. Ngày thuần dùng `LocalDate`.
- Trạng thái/loại: Java `enum` + `@Enumerated(EnumType.STRING)` + CHECK constraint trong DB.

## 6. Database

- `spring.jpa.hibernate.ddl-auto=validate`. **Không bao giờ** dùng `update`/`create`.
- Mọi thay đổi schema là một migration mới trong `db/migration/` dạng `V<số>__<mo_ta>.sql`.
- **Không sửa migration đã merge.** Muốn đổi thì viết migration mới.
- Đổi cấu trúc có dữ liệu theo kiểu **mở rộng rồi thu gọn**: thêm mới → chép dữ liệu →
  chuyển code → xóa cái cũ ở migration sau.
- Khóa ngoại `ON DELETE RESTRICT`. Mọi cột FK phải có index.
- Xóa mềm bằng `deleted_at` cho customers, products, product_variants.
- Đơn hàng, thanh toán, sổ điểm, thẻ kho **không bao giờ xóa cứng**, chỉ hủy hoặc ghi bút toán đảo.
- Bảng hay bị sửa đồng thời (inventories, loyalty_accounts) có cột `version` cho optimistic lock.

## 7. Truy vấn

- Không để N+1: dùng fetch join, `@EntityGraph`, hoặc projection.
- Danh sách **luôn phân trang** (`Pageable`), `size` tối đa 100.
- Báo cáo nặng dùng native query, không load entity rồi tính trong Java.

## 8. Đồng thời và chống trùng

- Trừ tồn kho bằng câu UPDATE có điều kiện (`WHERE on_hand - reserved >= :qty`); không đọc-rồi-ghi trong Java.
- Cộng điểm loyalty và ghi thanh toán phải idempotent: unique constraint theo nguồn giao dịch.
- API nhận dữ liệu từ bên ngoài (lead, đơn online) nhận header `Idempotency-Key`.
- Đồng bộ sang OpenSearch qua bảng `outbox_events`, không gọi OpenSearch trong cùng transaction.

## 9. API

- Tiền tố `/api/v1`. Danh từ số nhiều: `/customers`, `/projects/{id}/quotes`.
- Hành động không phải CRUD dùng sub-resource động từ: `POST /orders/{id}/confirm`.
- Lỗi trả `ProblemDetail` (RFC 7807) có thêm trường `code` (ví dụ `INVENTORY_INSUFFICIENT`),
  do `common.error.GlobalExceptionHandler` xử lý. Xung đột / hết hàng trả **409**.
- Phân quyền bằng `@PreAuthorize`; sale chỉ thấy dữ liệu của mình, phải có test cho điều này.
- Xác thực bằng JWT (`Authorization: Bearer`). Vai trò nằm ở claim `role`, dùng `@PreAuthorize("hasRole('ADMIN')")`.
  Lấy người đang đăng nhập bằng `@AuthenticationPrincipal Jwt jwt` rồi `CurrentUser.from(jwt)` (id + vai trò), truyền xuống service.
- Phạm vi dữ liệu làm trong service (xem `CustomerService.visibleTo`); bản ghi ngoài phạm vi trả 404 như không tồn tại.
- Danh sách trả `common.web.PageResponse` (content, number, size, totalElements, totalPages), không trả `Page` của Spring.
  Tham số lọc gom vào một record `XxxSearchRequest` (`@ModelAttribute`, `size` tối đa 100).
- Test API tạo token bằng `support.TestTokens`, dọn DB bằng `support.DatabaseCleaner` (thêm bảng mới vào câu TRUNCATE).
  Endpoint mới mặc định phải đăng nhập; muốn mở công khai thì thêm vào `SecurityConfig` và nêu lý do trong PR.
- Lấy giờ hiện tại qua bean `Clock`, không gọi `Instant.now()` trực tiếp, để test cố định được thời gian.
- Mỗi endpoint có mô tả springdoc (`@Operation`) và ví dụ request.
- **Đổi request/response phải ghi rõ trong PR** vì repo frontend phụ thuộc vào hợp đồng API.

## 10. Test

- Nghiệp vụ tính tiền, điểm, tồn kho: **viết test trước** (TDD).
- Unit test: JUnit 5 + Mockito cho service. Tên test mô tả hành vi:
  `shouldRejectOrder_whenStockIsInsufficient`.
- Integration test: `@SpringBootTest` + `@ActiveProfiles("test")` + `@Import(TestcontainersConfiguration.class)`.
  Dùng Testcontainers với PostgreSQL, Redis thật. **Không dùng H2.**
- Test API bằng RestAssured, kiểm tra cả 401/403 và 409.
- Mỗi bug fix kèm một test tái hiện bug đó.
- **Không bao giờ** tắt test, thêm `@Disabled`, hay hạ assertion để CI xanh.
  Test fail mà không sửa được thì dừng lại và báo.
- Mục tiêu coverage tầng service ≥ 70%.

## 11. Bảo mật và log

- Không commit secret. Đọc từ biến môi trường; cập nhật `.env.example` khi thêm biến.
- Mật khẩu hash bằng BCrypt.
- Log JSON ngoài profile `local`; mỗi request có `correlationId` (MDC).
- Không log mật khẩu, token, số điện thoại đầy đủ.

## 12. Git

- Nhánh: `feat/<ten>`, `fix/<ten>`, `chore/<ten>`. Không commit thẳng vào `main`.
- Commit theo Conventional Commits: `feat(order): reserve stock on confirm`. Commit nhỏ, mỗi commit build được.
- **Agent không tự push và không tự merge.** Dừng lại để người review.

## 13. Cách agent làm việc trong repo này

1. Đọc file này và các file liên quan trước khi sửa.
2. Task lớn thì nêu kế hoạch ngắn (các file sẽ tạo/sửa) trước khi viết code.
3. Chỉ làm đúng phạm vi task. Thấy vấn đề ngoài phạm vi thì ghi lại, không tự sửa.
4. Không thêm dependency mới nếu chưa nêu lý do.
5. Chạy `./mvnw verify` trước khi báo xong, sửa đến khi xanh.
6. Kết thúc bằng tóm tắt: đã làm gì, đã chạy lệnh gì, còn gì chưa làm hoặc cần người quyết định.
