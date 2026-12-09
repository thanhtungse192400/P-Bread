# AGENTS.md — Coding Rules, Architecture & Plugin Governance (P-Bread)

Tài liệu này là **nguồn quy tắc cao nhất (Source of Truth)** cho toàn bộ dự án **P-Bread** (Web Quản lý Bán hàng & Dòng tiền Quán Bánh Mì — `FE/`: React TypeScript, `BE/`: Java Spring Boot, DB: PostgreSQL).

Mọi AI Agent và plugin hoạt động trong repo này **bắt buộc** tuân thủ các quy tắc dưới đây. Nếu phát hiện yêu cầu mâu thuẫn hoặc chưa rõ ràng, **DỪNG LẠI VÀ HỎI USER** thay vì tự suy đoán.

---

## 1. Quy tắc Tương tác Bắt buộc (Mandatory Pre-Code Checks)

### 1.1. Luôn hỏi về Phân trang trước khi viết API `GET`
- **QUY TẮC CỨNG:** Trước khi viết bất kỳ endpoint `GET` nào trả về danh sách (collection) — ví dụ `GET /orders`, `GET /products`, `GET /ledger`, `GET /categories` — **BẮT BUỘC hỏi user trước: "API GET này có cần phân trang (Pagination) hay không?"**
- Không tự ý giả định dùng `List<T>` hay `Page<T>`.
- Nếu user chọn **Có phân trang**:
  - Nhận `Pageable` (`page`, `size`, `sort`) với giới hạn `maxPageSize` (mặc định tối đa `100`) để chống query quá tải.
  - Trả về DTO chuẩn `PageResponse<T>` (`items`, `page`, `size`, `totalElements`, `totalPages`, `hasNext`), **không trả trực tiếp** `org.springframework.data.domain.Page` raw ra JSON.
- Nếu user chọn **Không phân trang**:
  - Trả về `List<T>` bọc trong `ApiResponse<List<T>>` (chỉ phù hợp danh mục/tập dữ liệu nhỏ hoặc có bộ lọc bắt buộc).

### 1.2. Không tự ý thêm tính năng / đổi phạm vi
- Chỉ triển khai đúng phạm vi user yêu cầu; không tự ý thêm Redis, Kafka, Elasticsearch hoặc microservice khi chưa được yêu cầu.
- Khi sửa một module, không tự ý refactor hay xóa logic không liên quan ở module khác.

---

## 2. Quy tắc Phối hợp & Ưu tiên Plugin (Plugin Harmonization)

Dự án sử dụng các plugin Antigravity đã cài (`superpowers`, `ponytail`, `ui-ux-pro-max`, `antigravity-skills-dev`). Để tránh xung đột quy tắc giữa các plugin, áp dụng thứ tự ưu tiên sau:

1. **Ưu tiên số 1 — `AGENTS.md` (file này):** Các quy tắc cứng về Layered Architecture, `Service` Interface, `Validation` Interface, `GlobalExceptionHandler`, cấm logic ở Controller, hỏi phân trang trước `GET`, dùng `BigDecimal` cho tiền tệ **KHÔNG ĐƯỢC BỊ BẤT KỲ PLUGIN NÀO GHI ĐÈ**.
2. **Phối hợp với `ponytail`:**
   - **Không dùng `ponytail` để bỏ tầng/bỏ interface:** Tuyệt đối không viện lý do "minimal diff / no abstraction" để xóa `Service` interface, gộp `Validation` vào `Service`, hay nhét logic vào `Controller`.
   - **Dùng `ponytail` đúng chỗ:** Chỉ áp dụng *bên trong từng layer* để viết code gọn nhất có thể, tránh tạo thêm helper/wrapper/config thừa không ai yêu cầu và tránh over-engineering ngoài bộ khung chuẩn.
3. **Phối hợp với `superpowers`:**
   - Áp dụng `test-driven-development` cho các nghiệp vụ tài chính lõi (tính chiết khấu `BigDecimal`, cộng/trừ 3 quỹ, tất toán không trùng doanh thu, Webhook idempotency, `ValidationImpl`).
   - Áp dụng `systematic-debugging` khi gặp bug/test fail (tìm root cause trước khi sửa).
   - Áp dụng `verification-before-completion`: **luôn chạy lệnh kiểm chứng thực tế** (`mvn test` cho `BE/`, `npm run typecheck && npm run build` cho `FE/`) trước khi tuyên bố hoàn thành.
4. **Phối hợp với `ui-ux-pro-max`:**
   - Mọi màn hình mới hoặc chỉnh sửa giao diện trong `FE/` phải tham chiếu `ui-ux-pro-max` / `ui-styling` / `design-system` (ưu tiên mobile-first tại quầy: touch target >= `44x44px`, độ tương phản đạt WCAG >= 4.5:1, không tràn ngang, semantic tokens).
5. **Phối hợp với `antigravity-skills-dev`:**
   - Dùng đúng skill chuyên sâu theo tác vụ: `postgresql` & `database-migrations-sql-migrations` (DB/Flyway), `java-pro` & `backend-architect` (`BE/`), `typescript-pro` & `react-state-management` (`FE/`), `auth-implementation-patterns` (JWT/RBAC), `github-actions-templates` (CI/CD).

---

## 3. Kiến trúc Phân tầng (Strict Layered Architecture — `BE/`)

Backend Java Spring Boot (`BE/`) bắt buộc tuân thủ **Layered Architecture** với luồng phụ thuộc **1 chiều**:

```text
Controller  --->  Service (Interface)  --->  Validation (Interface)
                        |                           |
                        v                           v
                  ServiceImpl  ------------>  Repository  --->  Entity / DB
                        |
                        v
                     Mapper  <--->  DTO (Request / Response)
```

### 3.1. Cấu trúc Package chuẩn trong `BE/`
```text
com.pbread
├── config/                 # Security, JWT, CORS, OpenAPI, Auditing, Timezone
├── common/
│   ├── response/           # ApiResponse<T>, PageResponse<T>, ApiErrorResponse
│   ├── constant/           # ErrorCode, PaymentType, FundType, UserRole...
│   └── util/               # Pure stateless utilities
├── exception/
│   ├── GlobalExceptionHandler.java
│   ├── AppException.java
│   ├── ResourceNotFoundException.java
│   ├── BusinessValidationException.java
│   ├── DuplicateResourceException.java
│   └── ForbiddenOperationException.java
└── module/<domain>/        # vd: auth, catalog, channel, order, ledger, webhook, report
    ├── controller/         # Chỉ nhận HTTP Request & trả HTTP Response
    ├── dto/
    │   ├── request/        # Input DTO (kèm Jakarta Bean Validation)
    │   └── response/       # Output DTO
    ├── entity/             # JPA Entity (tuyệt đối không trả trực tiếp ra Controller)
    ├── mapper/             # MapStruct / Mapper chuyển đổi Entity <-> DTO
    ├── repository/         # Spring Data JPA Repository
    ├── service/
    │   ├── <Domain>Service.java         # BẮT BUỘC: Interface
    │   └── impl/
    │       └── <Domain>ServiceImpl.java # Implementation
    └── validation/
        ├── <Domain>Validation.java      # BẮT BUỘC: Interface gộp theo domain
        └── impl/
            └── <Domain>ValidationImpl.java
```

### 3.2. Quy tắc từng tầng

#### A. Controller (`controller/`) — KHÔNG CODE LOGIC TẠI CONTROLLER
- Controller **chỉ được làm đúng 3 việc**:
  1. Nhận HTTP Request (`@Valid @RequestBody`, `@PathVariable`, `@RequestParam`).
  2. Gọi **duy nhất tầng `Service` (qua Interface)**.
  3. Trả về `ResponseEntity<ApiResponse<T>>` với HTTP status phù hợp.
- **NGHIÊM CẤM trong Controller:**
  - Không viết `if / else` xử lý nghiệp vụ.
  - Không tính toán tiền, chiết khấu, số lượng tồn kho.
  - Không inject `Repository` hoặc `Validation` trực tiếp vào Controller.
  - Không trả thẳng JPA `Entity` ra response.

```java
@RestController
@RequestMapping("/api/v1/bills")
@RequiredArgsConstructor
public class BillController {

    private final BillService billService; // Luôn inject Interface

    @PostMapping
    public ResponseEntity<ApiResponse<BillResponse>> create(@Valid @RequestBody CreateBillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(billService.create(request)));
    }
}
```

#### B. Service (`service/` & `service/impl/`) — BẮT BUỘC CÓ INTERFACE
- Mọi Service **bắt buộc** có cặp `<Domain>Service` (interface) và `<Domain>ServiceImpl` (`@Service`).
- Service A gọi Service B phải inject **interface** của Service B (không inject `Impl`).
- Quản lý Transaction nằm ở `ServiceImpl`:
  - Ghi/cập nhật đa bảng: `@Transactional(rollbackFor = Exception.class)`.
  - Chỉ đọc: `@Transactional(readOnly = true)`.

#### C. Validation (`validation/` & `validation/impl/`) — GOM NHÓM THEO DOMAIN & CÓ INTERFACE
- **Bắt buộc tách package `validation` riêng** cho mọi kiểm tra nghiệp vụ.
- **QUY TẮC GOM FILE:** Không tách vụn thành nhiều file theo từng action (KHÔNG tạo `CreateBillValidation`, `UpdateBillValidation`, `DeleteBillValidation`). Gom toàn bộ validation của 1 domain vào **1 Interface + 1 Impl**:
  - Interface: `BillValidation` (`validateCreate`, `validateUpdate`, `validateCancel`...)
  - Implementation: `BillValidationImpl` (`@Component`)
- Phân tách rạch ròi 2 lớp:
  - **Input Format Validation (ở Request DTO):** Dùng `jakarta.validation` (`@NotBlank`, `@NotNull`, `@Positive`, `@Size`...).
  - **Business Rule Validation (ở `validation/` package):** Kiểm tra tồn tại DB, trùng mã, đủ tồn kho, đúng trạng thái cho phép sửa/hủy, khớp số tiền thanh toán, kiểm tra quyền thao tác.

#### D. Global Exception Handling (`exception/GlobalExceptionHandler.java`)
- **Bắt buộc** dùng `@RestControllerAdvice` (`GlobalExceptionHandler`) xử lý tập trung, không viết `try-catch` lặp lại ở Controller.
- Bắt đầy đủ và trả về chuẩn `ApiErrorResponse` (`timestamp`, `status`, `errorCode`, `message`, `fieldErrors`, `path`):
  1. `AppException` & subclass (`404`, `400`, `409`, `403`).
  2. `MethodArgumentNotValidException` & `ConstraintViolationException` (`400` + danh sách `fieldErrors`).
  3. `HttpMessageNotReadableException` & `MethodArgumentTypeMismatchException` (`400`).
  4. `DataIntegrityViolationException` (`409` — không leak SQL/tên bảng thật).
  5. `AuthenticationException` (`401`), `AccessDeniedException` (`403`).
  6. `Exception` fallback (`500` — `log.error` đầy đủ stacktrace tại server, trả message an toàn cho client).

---

## 4. Tiêu chuẩn Code Sạch (Zero Garbage Code)

- **Không rác:** Không comment out code cũ, không unused imports/variables/methods, không tạo DTO/class rỗng chưa dùng, không `System.out.println` hay `e.printStackTrace()` (dùng `@Slf4j`).
- **Comment đúng chỗ:** Không comment điều code đã nói rõ; chỉ comment ngắn giải thích **TẠI SAO (WHY)** khi có ràng buộc nghiệp vụ đặc biệt.
- **Không Magic Numbers / Magic Strings:** Dùng `enum` hoặc constants rõ nghĩa; mọi secret/config đặt trong `application.yml` đọc từ `${ENV_VAR}`.
- **Hàm gọn:** Mỗi method làm 1 việc; quá ~40–50 dòng hoặc lồng quá 3 tầng `if/for` phải tách nhỏ.
- **Constructor Injection:** Dùng `@RequiredArgsConstructor` với `private final`. **Cấm dùng `@Autowired` field injection.**

---

## 5. Quy chuẩn Frontend (`FE/` — React + TypeScript)

- **Strict TypeScript:** Bật `"strict": true`. **Cấm dùng `any`**, tránh `as unknown as ...`.
- **Tách tầng theo feature (`FE/src/features/<domain>/`):**
  - `types.ts`: Type/Interface khớp 1-1 với Backend DTO.
  - `api.ts`: Hàm gọi API thuần qua Axios instance chung.
  - `hooks.ts`: TanStack Query (`useQuery`, `useMutation`) quản lý cache & `invalidateQueries`.
  - `components/`: UI components sạch, không gọi `axios`/`fetch` trực tiếp trong component.
- **Form & Validation:** Dùng `React Hook Form` + `Zod`.
- **Đủ trạng thái UI:** Mọi màn hình dữ liệu xử lý đủ `loading`, `error`, `empty`.
- **Chống bấm đúp (Double Submit):** Disable nút Tạo đơn / Xác nhận / Thanh toán khi `mutation.isPending === true`.

---

## 6. Danh sách Lỗi AI Hay Mắc Phải & Cách Phòng Tránh (AI Pitfalls)

AI bắt buộc tự rà soát trước khi kết thúc mỗi lần viết code:

### 6.1. Lỗi Backend (`BE/` — Java Spring Boot & PostgreSQL)
1. **Dùng `double` / `float` cho tiền tệ hoặc khối lượng (`kg`):** Bắt buộc dùng `BigDecimal` (tạo từ `String` hoặc `BigDecimal.valueOf`, `RoundingMode.HALF_UP`).
2. **So sánh `BigDecimal` bằng `.equals()`:** `new BigDecimal("100.00").equals(new BigDecimal("100"))` trả `false` do khác scale! **Luôn dùng `.compareTo(...) == 0`**.
3. **Trả trực tiếp JPA `@Entity` ra Controller:** Gây `LazyInitializationException`, vòng lặp JSON vô hạn và lộ trường nhạy cảm. Luôn map qua DTO.
4. **Dùng Lombok `@Data` trên `@Entity`:** Phá hỏng `equals`/`hashCode` với Hibernate proxy và kéo Lazy relations khi gọi `toString()`. Dùng `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@Builder`.
5. **Lỗi N+1 Query:** Dùng `@EntityGraph` hoặc `JOIN FETCH`; đặt `FetchType.LAZY` mặc định cho `@ManyToOne` / `@OneToOne`.
6. **Lỗi `@Transactional` Self-Invocation:** Gọi `this.methodWithTx()` trong cùng `ServiceImpl` khiến Spring Proxy bỏ qua transaction.
7. **Thiếu Idempotency, Race Condition & Deadlock (Thanh toán QR, Webhook, Số dư quỹ, Tồn kho):**
   - Toàn bộ PK dùng **UUIDv7** (sinh bằng `uuid-creator` ở Java / `generate_uuidv7()` ở PG16), tuyệt đối không dùng `SERIAL`/`AUTO_INCREMENT` hay `UUIDv4`.
   - Mọi request khởi tạo thanh toán bắt buộc có **`Idempotency-Key` (`UUID`)** (`UNIQUE` trong `payment_attempts`) và phiên `BANK_QR` có `expires_at = created_at + 5 minutes` (FE đếm ngược theo `remaining_seconds` từ server, không trừ trực tiếp theo giờ client).
   - **Thứ tự khóa chống Deadlock (Lock Ordering bắt buộc):** Khi dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`), luôn khóa đúng thứ tự cố định: `orders` -> `payment_attempts` -> `products` (`ORDER BY id ASC`) -> `funds` (`ORDER BY id ASC`), kèm `lock_timeout = 5s`.
   - **Sổ cái bất biến & Xử lý rớt mạng/chuyển 2 lần:** Không sửa đè hay xóa cứng bút toán `ledger_transactions` đã gắn đơn/ngân hàng (dùng `REFUND_REVERSAL`). Webhook về muộn sau 5 phút phải tự đối soát `payment_attempts` qua `payment_reference`; nếu đơn đã `PAID` trước đó (khách chuyển 2 lần) thì **không cộng doanh thu lần 2**, ghi log `DUPLICATE_PAYMENT_FOR_ORDER` để hoàn tiền.
8. **Nhầm `javax.*` (Spring Boot 2) với `jakarta.*` (Spring Boot 3):** Chỉ dùng `jakarta.*`, không dùng API đã xóa ở Spring Security 6 (`WebSecurityConfigurerAdapter`, `antMatchers`).
9. **Sửa tay DB hoặc sửa file Flyway Migration đã chạy:** DB PostgreSQL chạy 100% qua **Docker Compose + Flyway** (`spring.jpa.hibernate.ddl-auto=validate`, `spring.flyway.clean-disabled=true`). Mọi thay đổi schema phải tạo file migration mới tăng dần (`V2__...`, `V3__...`); tuyệt đối không sửa tay trực tiếp bảng/cột trong DB.
10. **Nuốt Exception:** Không viết `catch (Exception e) { return null; }`; ném custom `AppException` cho `GlobalExceptionHandler`.
11. **Lệch múi giờ (Timezone Drift):** Lưu DB bằng `TIMESTAMPTZ` (`Instant` / `OffsetDateTime`), quy đổi tường minh về `Asia/Ho_Chi_Minh` (`UTC+7`) khi tổng hợp báo cáo ngày/tháng.
12. **Hardcode Secret / Password / API Key:** Luôn dùng biến môi trường + file `.env.example` (không commit `.env`).
13. **Mâu thuẫn đường dẫn Monorepo trong CI/CD:** Repo dùng tên thư mục **`FE/`** và **`BE/`** (viết hoa), kiểm tra chính xác working-directory trong GitHub Actions (Linux runner phân biệt hoa/thường!).

### 6.2. Lỗi Frontend (`FE/` — React + TypeScript)
1. **Fetch API bằng `useEffect` thủ công thay vì TanStack Query:** Dễ gây race condition và lệch cache.
2. **Quên `invalidateQueries` sau khi tạo đơn / sửa thu-chi:** UI không cập nhật lại số dư quỹ và danh sách đơn.
3. **Lấy kết quả tính tiền ở FE làm dữ liệu lưu DB:** FE chỉ preview; **BE luôn là Single Source of Truth** tính `gross_amount`, `commission_fee`, `net_amount`.
4. **Quên cleanup Polling/SSE khi đóng popup QR:** Gây spam request và rò rỉ bộ nhớ.

---

## 7. Checklist Tự Kiểm Tra Trước Khi Báo Hoàn Thành

- [ ] Có endpoint `GET` danh sách mới nào chưa? Nếu có, **đã hỏi user về phân trang trước khi code chưa**?
- [ ] Controller đã sạch hoàn toàn business logic và chỉ gọi `Service` interface chưa?
- [ ] Mọi `Service` đã có Interface + Impl chưa?
- [ ] Mọi business validation đã nằm trong package `validation/` (gom theo domain thành `<Domain>Validation` + `Impl`) chưa?
- [ ] Mọi lỗi có đi qua `GlobalExceptionHandler` và không nuốt exception không?
- [ ] Tiền tệ & số lượng đã dùng `BigDecimal` (so sánh bằng `compareTo`), thao tác đa bảng đã bọc `@Transactional` chưa?
- [ ] Không có plugin nào (như `ponytail`) vô tình bỏ qua tầng/interface quy định trong `AGENTS.md`?
- [ ] Đã dọn sạch unused imports, dead code, comment rác và `System.out.println` chưa?
- [ ] Đã chạy kiểm chứng build/test thực tế thành công (`mvn test` / `npm run typecheck && npm run build`) chưa?
