# Kế hoạch Dự án & Bộ Yêu cầu: P-Bread (Web Quản lý Quán Bánh Mì)

Tài liệu này tổng hợp đầy đủ yêu cầu cơ bản, kiến trúc hệ thống, danh sách API lõi, quy trình CI/CD và lộ trình triển khai cho **P-Bread** (`FE/`: React TypeScript, `BE/`: Java Spring Boot, DB: PostgreSQL).

---

## 1. Tổng quan & Phạm vi Dự án

- **Mục tiêu:** Quản lý tập trung toàn bộ hoạt động bán hàng tại quầy và trên app giao đồ ăn cho **1 quán bánh mì**, kiểm soát chặt chẽ **dòng tiền 3 quỹ**, **số lượng hàng hóa/nguyên liệu nhập-bán**, và tự động xác nhận chuyển khoản qua **VietQR động**.
- **Đối tượng sử dụng:**
  - **Chủ quán (`OWNER`):** Toàn quyền quản trị danh mục, sản phẩm, kênh bán, nhân viên, đối soát ví app và xem báo cáo doanh thu/lợi nhuận.
  - **Nhân viên (`STAFF` - 1 đến 2 người):** Tạo đơn nhanh tại quầy/app, sinh QR thanh toán, xem lịch sử biên lai, ghi nhận thu/chi cơ bản và cập nhật số lượng nhập/bán trong ngày.
- **Phạm vi v1 (MVP - Tối giản tại quầy):**
  - Lưu biên lai điện tử & hiển thị trạng thái thanh toán trên web.
  - Chưa làm ở v1: Loa đọc giọng nói (TTS), in máy in nhiệt, chốt ca kiểm đếm két cuối ca, app Android riêng đọc thông báo.

---

## 2. Danh sách Yêu cầu Cơ bản (Requirements)

### 2.1. Yêu cầu Chức năng (Functional Requirements)

#### Module 1: Xác thực & Phân quyền (Auth & RBAC)
- **FR-01:** Đăng nhập bằng tài khoản/mật khẩu (JWT Access Token + Refresh Token).
- **FR-02:** Phân quyền rõ ràng giữa `OWNER` và `STAFF`:
  - `STAFF` không được xóa/sửa giao dịch thu/chi cũ đã chốt, không xem báo cáo lợi nhuận ròng tổng hợp, không quản lý tài khoản nhân viên hoặc tỷ lệ chiết khấu kênh bán.
- **FR-03:** `OWNER` tạo, khóa/mở khóa và đặt lại mật khẩu cho tài khoản `STAFF`.

#### Module 2: Danh mục & Sản phẩm / Nguyên liệu (CRUD + Số lượng)
- **FR-04:** CRUD **Danh mục** phân biệt 3 nhóm:
  - `MENU_ITEM` (Món bán): Bánh mì thịt, Bánh mì ốp la, Nước uống, Topping...
  - `INGREDIENT` (Hàng nhập/Nguyên liệu): Vỏ bánh mì (`ổ`), Thịt heo (`kg`), Pate (`kg`), Trứng (`quả`)...
  - `EXPENSE_CATEGORY` (Hạng mục chi): Nhập nguyên liệu, Mặt bằng, Điện nước, Bao bì...
- **FR-05:** CRUD **Sản phẩm / Mặt hàng** với đầy đủ thuộc tính:
  - Tên, mã SKU, danh mục, đơn vị tính (`ổ`, `kg`, `quả`, `chai`, `gói`...).
  - Giá bán (`sell_price`) / Giá nhập tham khảo (`cost_price`).
  - Các trường số lượng: **Số lượng nhập (`imported_qty`)**, **Số lượng tồn hiện tại (`stock_qty`)**, **Số lượng đã bán (`sold_qty`)**, và **Ngưỡng cảnh báo sắp hết (`low_stock_threshold`)**.
  - Trạng thái (`ACTIVE` / `OUT_OF_STOCK` / `INACTIVE`).
- **FR-06:** Tự động cập nhật số lượng:
  - Tạo đơn bán thành công -> Tăng `sold_qty` và trừ `stock_qty` (khi bật `track_inventory`).
  - Tạo phiếu **Chi nhập hàng** gắn nguyên liệu -> Cộng `imported_qty` và `stock_qty`.

#### Module 3: Danh mục Kênh bán & Đối tác thứ 3 (Sales Channels CRUD)
- **FR-07:** CRUD **Danh mục Kênh bán**: Tại quầy (`DIRECT`), ShopeeFood, GrabFood, BeFood, Xanh SM...
- **FR-08:** Cấu hình cho từng kênh: `% chiết khấu sàn mặc định`, phương thức thanh toán mặc định (`CASH`, `BANK_QR`, `APP_PREPAID`, `APP_COD`), bắt buộc nhập mã đơn app hay không.

#### Module 4: Tạo đơn hàng, Biên lai & VietQR theo đơn
- **FR-09 (Đơn tại quầy):** Chọn món + số lượng -> Chọn Tiền mặt hoặc Chuyển khoản QR.
  - **Tiền mặt (`CASH`):** Hoàn tất ngay -> Biên lai `PAID` -> Cộng quỹ `CASH` + ghi Sổ Thu.
  - **Chuyển khoản QR (`BANK_QR`):** Tạo đơn `PENDING` -> Sinh **VietQR động** (STK chủ quán, đúng số tiền, nội dung CK mã đơn `BM...`) -> Tự động chuyển `PAID` khi nhận Webhook ngân hàng (có nút xác nhận thủ công dự phòng).
- **FR-10 (Đơn nổ từ App Shopee/Grab — Phiếu tạo nhanh):**
  - Chọn kênh -> Mở **Form tạo nhanh** theo cấu hình kênh (mã đơn app, món/số lượng, tổng tiền, loại thanh toán):
    - **Khách trả trước trên app (`APP_PREPAID`):** Tự tính `net_amount = gross_amount - commission_fee` -> Đơn `PAID` -> Cộng tiền thực nhận vào **Quỹ chờ đối soát App (`APP_WALLET`)** -> Ghi sổ đơn & sổ thu chi theo loại nguồn.
    - **Tài xế trả tiền mặt (`APP_COD`):** Cộng tiền mặt vào quỹ `CASH`, ghi nhận phần hoa hồng tương ứng.
- **FR-11 (Quản lý Biên lai):** Lưu đầy đủ lịch sử đơn hàng/biên lai, tìm kiếm/lọc theo ngày, kênh, phương thức thanh toán; hủy đơn kèm lý do & hoàn tồn/dòng tiền theo quyền.

#### Module 5: Quản lý Thu / Chi (Cashflow CRUD) & Dòng tiền 3 Quỹ
- **FR-12 (3 Quỹ tách biệt):** `CASH` (tiền mặt tại két), `BANK` (ngân hàng), `APP_WALLET` (quỹ chờ đối soát theo từng app).
- **FR-13 (CRUD Thu / Chi):** Tạo, xem, sửa, xóa mềm phiếu Thu (`INCOME`) / Chi (`EXPENSE`); phiếu chi nhập hàng liên kết trực tiếp số lượng nguyên liệu nhập.
- **FR-14 (Tất toán Ví App - Settlement):** Ghi nhận giao dịch chuyển tiền từ `APP_WALLET` sang `BANK` (`TRANSFER_SETTLEMENT`) khi app chuyển khoản payout — **không tính trùng doanh thu**.

#### Module 6: Tích hợp Thanh toán & Chuẩn hóa Backend API
- **FR-15 (Webhook Ngân hàng - SePay / Casso):** Endpoint bảo mật nhận biến động số dư, parse mã đơn `BM...`, kiểm tra số tiền, xử lý idempotency (`external_ref_id` unique), chuyển đơn sang `PAID` và cập nhật quỹ `BANK`.
- **FR-16 (API Ghi nhận Giao dịch Chuẩn hóa):** Service & API chung xử lý theo `payment_type` (`CASH`, `BANK_QR`, `APP_PREPAID`, `APP_COD`), sẵn sàng mở rộng kết nối Webhook/Extension trong tương lai.
- **FR-17 (Đối soát cuối ngày):** Import file CSV/Excel từ ShopeeFood/GrabFood so khớp với đơn nhân viên đã ghi trong ngày.

#### Module 7: Báo cáo & Dashboard
- **FR-18:** Thống kê theo ngày/tuần/tháng: doanh thu gộp, chiết khấu sàn, doanh thu thực nhận, tổng chi, lợi nhuận ước tính, số dư 3 quỹ, số lượng bán theo món và cảnh báo tồn thấp.

---

### 2.2. Yêu cầu Phi chức năng (Non-Functional Requirements)

- **Toàn vẹn dữ liệu tài chính (ACID & Idempotency):** Mọi luồng tạo đơn + trừ kho + cộng quỹ bọc trong `@Transactional`; Webhook ngân hàng chống ghi trùng; dùng locking khi cập nhật số dư quỹ và tồn kho.
- **Cập nhật QR nhanh:** Trạng thái `PAID` phản hồi trên UI trong 2–5 giây (SSE hoặc Polling khi mở popup QR).
- **Responsive Mobile-first:** Thao tác mượt trên điện thoại (iOS/Android) tại quầy.
- **Bảo mật:** BCrypt password, JWT + Refresh Token, Webhook API Key, CORS giới hạn domain Vercel.

---

## 3. Kiến trúc & Cấu trúc Monorepo

```text
P-Bread/
├── .github/workflows/
│   ├── fe-ci.yml              # Lint, Typecheck, Vite build (working-directory: FE)
│   └── be-ci-cd.yml           # Maven verify, Docker build & push GHCR (working-directory: BE)
├── FE/                        # React + TypeScript + Vite + TailwindCSS (Deploy: Vercel)
├── BE/                        # Java 21 + Spring Boot 3 + Flyway + PostgreSQL (Deploy: Docker)
├── docs/
│   ├── PROJECT_PLAN.md
│   └── DATABASE_DESIGN.md
├── AGENTS.md
└── README.md
```

---

## 4. Thiết kế API Cốt lõi (`BE/` — Spring Boot REST)

> **Lưu ý:** Theo `AGENTS.md`, trước khi code từng endpoint `GET` danh sách, luôn xác nhận lại với user có dùng phân trang (`PageResponse<T>`) hay trả `List<T>`.

| Nhóm | Method & Endpoint | Mô tả & Quyền |
| :--- | :--- | :--- |
| **Auth** | `POST /api/v1/auth/login`, `/refresh` | Đăng nhập, làm mới JWT (`Public`) |
| **Users** | `GET / POST / PATCH /api/v1/users` | Quản lý tài khoản nhân viên (`OWNER`) |
| **Catalog** | `GET / POST / PUT / DELETE /api/v1/categories` <br> `GET / POST / PUT / DELETE /api/v1/products` <br> `POST /api/v1/products/{id}/adjust-stock` | CRUD danh mục, món bán, nguyên liệu & điều chỉnh số lượng |
| **Channels** | `GET / POST / PUT /api/v1/channels` | CRUD danh mục kênh bán Shopee/Grab/Tại quầy + `% chiết khấu` |
| **Orders** | `POST /api/v1/orders` <br> `GET /api/v1/orders`, `/{id}` <br> `POST /api/v1/orders/{id}/confirm-payment` <br> `POST /api/v1/orders/{id}/cancel` <br> `GET /api/v1/orders/{id}/status-stream` | Tạo đơn tại quầy (kèm QR) / phiếu nhanh app, xem biên lai, API xác nhận thanh toán chuẩn hóa theo loại, hủy đơn, cập nhật trạng thái QR |
| **Ledger & Funds** | `GET / POST / PUT / DELETE /api/v1/ledger` <br> `GET /api/v1/funds` <br> `POST /api/v1/funds/settle` | CRUD phiếu Thu/Chi (gắn nhập nguyên liệu), xem số dư 3 quỹ, tất toán Ví App về Ngân hàng |
| **Webhook & Reconcile** | `POST /api/v1/webhooks/bank` <br> `POST /api/v1/reconciliation/import` | Webhook SePay/Casso đối soát QR; Import CSV Shopee/Grab cuối ngày |
| **Reports** | `GET /api/v1/reports/dashboard?from=&to=` | Thống kê doanh thu gộp/ròng, chi phí, lợi nhuận, số dư 3 quỹ (`OWNER`) |

---

## 5. Lộ trình Triển khai (5 Giai đoạn)

1. **Giai đoạn 1 — Hạ tầng, DB & Auth:** Thiết kế CSDL (Logical -> Conceptual -> Physical PostgreSQL), khởi tạo `FE/` + `BE/`, Flyway `V1__init.sql`, CI/CD GitHub Actions, Auth JWT (`OWNER`/`STAFF`).
2. **Giai đoạn 2 — Danh mục, Sản phẩm/Nguyên liệu & Kênh bán:** CRUD đầy đủ kèm trường số lượng và tự sinh ví `APP_WALLET` theo kênh bán.
3. **Giai đoạn 3 — Bán hàng, Phiếu nhanh App & Thu/Chi 3 Quỹ:** Unified Payment Service, biên lai điện tử, trừ kho / nhập nguyên liệu, tất toán ví app.
4. **Giai đoạn 4 — VietQR Động & Webhook Ngân hàng:** Sinh VietQR theo mã đơn, tích hợp SePay/Casso Webhook (idempotent), cập nhật trạng thái QR real-time trên `FE/`.
5. **Giai đoạn 5 — Đối soát CSV & Dashboard:** Import CSV đối soát Shopee/Grab, báo cáo lợi nhuận & tồn kho, viết test tự động và nghiệm thu thực tế tại quầy.
