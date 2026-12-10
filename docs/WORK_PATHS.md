# Lộ trình Chia Path & Mục tiêu Nghiệm thu (Work Paths & Goals) — P-Bread

Mỗi Path là một chặng hoàn chỉnh từ Database/Repository -> Validation -> Service -> Controller -> Automated Tests. Chỉ chuyển sang Path kế tiếp khi đạt đủ **Goal nghiệm thu** (`mvnw test` / `npm run build` xanh 100%).

---

## Path 1: Hạ tầng DB, GlobalException & Auth/AuthZ — [DONE]
- **Phạm vi:**
  - `docker-compose.yml` (PostgreSQL 16) + Flyway `V1__init_schema.sql` (11 bảng chuẩn 3NF, 100% `UUIDv7`).
  - Khung `BE/` Spring Boot 3, `ApiResponse`, `ApiErrorResponse`, `GlobalExceptionHandler`.
  - JWT (1 Access Token duy nhất), `SecurityContextHolder` (`SecurityContextHelper`), phân quyền `ADMIN` / `USER` (`register`, `login`, `me`, `changePassword`, `createUser`), Swagger `Authorize 🔒`.
- **Goal nghiệm thu:** Build sạch trên JDK 21/25, `9/9` integration tests pass, Swagger UI chạy và gắn Bearer token hoạt động.

---

## Path 2: Danh mục, Sản phẩm/Nguyên liệu & Kênh bán (Catalog & Sales Channels) — [DONE]
- **Phạm vi:**
  - Module `catalog`: CRUD `Category` (`MENU_ITEM`, `INGREDIENT`, `EXPENSE_CATEGORY`, `INCOME_CATEGORY`) và `Product` (đủ trường `unit`, `sell_price`, `cost_price`, `imported_qty`, `stock_qty`, `sold_qty`, `low_stock_threshold`, điều chỉnh tồn kho thủ công + ghi `InventoryMovement`).
  - Module `channel`: CRUD `SalesChannel` (`DIRECT`, `SHOPEEFOOD`, `GRABFOOD`... kèm `% chiết khấu`, `default_payment_type`); khi tạo kênh app mới có `APP_WALLET` thì tự khởi tạo ví tương ứng trong bảng `funds`.
  - Đầy đủ `Service` interface, `Validation` interface gộp theo domain (`CatalogValidation`, `ChannelValidation`), phân quyền `ADMIN` cho thao tác ghi/quản trị.
- **Goal nghiệm thu:** Pass toàn bộ integration tests cho CRUD danh mục, sản phẩm, điều chỉnh tồn kho, kênh bán & tự sinh ví app.

---

## Path 3: Sổ Thu/Chi CRUD, 3 Quỹ Dòng tiền & Nhập Nguyên liệu (Funds & Ledger) — [DONE]
- **Phạm vi:**
  - Module `ledger`: Xem số dư 3 quỹ (`CASH`, `BANK`, `APP_WALLET`), CRUD phiếu Thu (`INCOME`) / Chi (`EXPENSE`) bất biến có lưu `balance_after`.
  - Liên kết phiếu **Chi nhập nguyên liệu** -> tự động cộng `imported_qty` & `stock_qty` trên `products` và ghi `inventory_movements` (`IMPORT`) dưới Pessimistic Lock.
  - Nghiệp vụ **Tất toán Ví App (`TRANSFER_SETTLEMENT`)**: chuyển số dư từ `APP_WALLET` về `BANK`, đảm bảo không tính trùng doanh thu.
- **Goal nghiệm thu:** Pass toàn bộ test dòng tiền 3 quỹ, nhập hàng cộng kho đồng bộ trong 1 transaction, tất toán ví app chính xác đến từng đồng (`BigDecimal`).

---

## Path 4: Đơn hàng, Biên lai, Idempotency & VietQR Timeout 5 phút (Orders & Payments) — [DONE]
- **Phạm vi:**
  - Module `order` & `payment`: Tạo đơn tại quầy + Phiếu tạo nhanh đơn nổ Shopee/Grab theo cấu hình kênh bán; tự tính `commission_fee` & `net_amount` (`RoundingMode.HALF_UP`).
  - Khởi tạo `PaymentAttempt` bắt buộc header `Idempotency-Key` (`UUID`), chống bấm thanh toán 2 lần, tối đa 1 phiên đang chờ cho mỗi đơn.
  - Với `BANK_QR`: Sinh VietQR động gắn mã ngắn `payment_reference`, thiết lập `expires_at = NOW() + 5 minutes`, trả `remaining_seconds` chuẩn giờ server, job/lazy-check chuyển `EXPIRED` sau 5 phút.
  - Với `CASH` / `APP_PREPAID` / `APP_COD`: Chốt `PAID` ngay, trừ `stock_qty` + cộng `sold_qty` + cộng đúng quỹ theo Lock Ordering (`orders -> payment_attempts -> products -> funds`).
  - Nghiệp vụ hủy đơn & hoàn kho / hoàn quỹ (`REFUND_REVERSAL`).
- **Goal nghiệm thu:** Pass toàn bộ test tạo đơn, chống double-click bằng `Idempotency-Key`, hết hạn 5 phút, trừ/hoàn kho và khóa chống race condition.

---

## Path 5: Webhook Ngân hàng, Xử lý Rớt mạng/Chuyển đúp & Dashboard Báo cáo — [DONE]
- **Phạm vi:**
  - Module `webhook`: `POST /api/v1/webhooks/bank` (xác thực API Key SePay/Casso), ghi `bank_webhook_logs`, khớp `payment_reference`:
    - Đơn `PENDING` hoặc `EXPIRED` (Webhook về muộn sau khi rớt mạng) -> Chốt `PAID` (`PROCESSED` / `LATE_PROCESSED`), cộng quỹ `BANK`.
    - Đơn đã `PAID` (khách chuyển 2 lần cùng 1 đơn) -> Không cộng doanh thu lần 2, đánh dấu `DUPLICATE_PAYMENT_FOR_ORDER` / `OVERPAID`.
    - Lệch số tiền / không khớp mã -> Ghi `AMOUNT_MISMATCH` / `UNMATCHED` để Admin xử lý.
  - Module `reconciliation` & `report`: Import CSV đối soát cuối ngày từ Shopee/Grab; Dashboard tổng hợp doanh thu gộp, chiết khấu sàn, doanh thu thực nhận, tổng chi, lợi nhuận ròng, top món bán & cảnh báo nguyên liệu sắp hết (chuẩn múi giờ `Asia/Ho_Chi_Minh`).
- **Goal nghiệm thu:** Pass toàn bộ test giả lập Webhook (đúng hạn, rớt mạng về muộn, webhook bắn lặp, khách chuyển 2 lần, lệch tiền) và test số liệu Dashboard.

---

## Path 6: Frontend Web Quản trị (`FE/` — React + TypeScript + UI/UX Pro Max) — [DONE]
- **Phạm vi:**
  - Khởi tạo `FE/` (Vite + React + TypeScript strict + TailwindCSS + TanStack Query + React Hook Form + Zod).
  - Giao diện Mobile-first tại quầy: Đăng nhập JWT, Màn hình tạo đơn nhanh tại quầy & Phiếu nổ đơn Shopee/Grab, Popup VietQR có đồng hồ đếm ngược 5:00 tự nhảy trạng thái `PAID`, Quản lý Món & Nguyên liệu, Sổ Thu/Chi & 3 Quỹ, Lịch sử Biên lai, Dashboard Lợi nhuận.
- **Goal nghiệm thu:** `npm run lint`, `npm run typecheck`, `npm run build` pass 100%, kết nối mượt toàn bộ API `BE/`.

---

## Path 7: CI/CD GitHub Actions & Sẵn sàng Deploy — [DONE]
- **Phạm vi:**
  - `.github/workflows/fe-ci.yml` (working-directory `FE`) & `.github/workflows/be-ci-cd.yml` (working-directory `BE`, Maven test + Docker multi-stage build).
  - Cấu hình `vercel.json` cho `FE/` và tài liệu hướng dẫn vận hành Docker/Production trong `README.md`.
- **Goal nghiệm thu:** Pipeline CI/CD xanh trên GitHub, chạy thử trọn luồng trên PostgreSQL 16 Docker.
