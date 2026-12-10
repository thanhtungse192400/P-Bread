# Plan Tách Riêng Món Bán (Product) & Nguyên Liệu (Ingredient) — P-Bread

Tài liệu này tổng hợp thiết kế chi tiết đã chốt sau phiên rà soát nghiệp vụ để bạn (hoặc các phiên code kế tiếp) triển khai gọn gàng, đúng chuẩn `AGENTS.md`.

---

## 1. Các Điểm Bất Hợp Lý Ở Bản Cũ Cần Sửa

1. **Trộn chung `MENU_ITEM` & `INGREDIENT` trong bảng `products` và chung 1 giao diện:**
   - Nguyên liệu (như *Thịt kebab 10kg = 1.000.000₫*) bị ép có cột `sellPrice`, mã `SKU`, và chung danh mục với món bán.
2. **Món làm tại chỗ bị ép quản lý tồn kho:**
   - Bánh mì làm tại chỗ (`Bánh mì kebab`) không cần nhập `initialImportedQty` hay `lowStockThreshold`; chỉ cần đếm số lượng đã bán (`soldQty`), còn theo dõi tồn kho (`trackInventory`) chỉ là tùy chọn cho đồ đóng chai/lon.
3. **Nhập nguyên liệu và ghi Sổ Chi tách rời thành 2 bước:**
   - Đáng ra khi nhập mua `10 kg thịt kebab = 1.000.000₫`, chọn quỹ (`CASH` / `BANK`) là hệ thống phải **tự động ghi 1 phiếu `EXPENSE` vào `ledger_transactions` và trừ số dư quỹ đó luôn** trong cùng 1 transaction.
4. **Input số lượng ở Frontend:**
   - Cho phép nhập số thập phân ở món bán theo ổ (`80.001`) thay vì khóa số nguyên (`step="1"`) cho món bán, và chỉ mở số lẻ (`step="0.001"`) cho nguyên liệu cân theo `kg`.

---

## 2. Thiết Kế Nghiệp Vụ Mới (Đã Chốt)

### A. Món bán (`Product` — `MENU_ITEM`)
- **Độc lập hoàn toàn với Nguyên liệu** (không trừ công thức tự động khi bán để tránh lệch thực tế quán).
- **Trường cần giữ khi tạo/sửa:** `categoryId` (`MENU_ITEM`), `name`, `sku`, `unit` (`ổ`, `ly`, `lon`...), `sellPrice`, `status` (`ACTIVE` / `OUT_OF_STOCK` / `INACTIVE`), và tùy chọn `trackInventory` (mặc định `false` cho bánh mì làm tại chỗ; bật `true` nếu bán nước ngọt đóng chai cần đếm tồn).
- Tự động tăng `soldQty` mỗi khi chốt đơn bán.

### B. Nguyên liệu (`Ingredient` + `IngredientMovement`)
- **Phục vụ 2 mục tiêu chính:** Ghi nhận số lượng nhập-dùng trong ngày và hạch toán tiền chi nhập nguyên liệu vào Sổ quỹ.
- **Luồng 1 — Nhập mua nguyên liệu (`POST /api/v1/ingredients` hoặc `POST /api/v1/ingredients/{id}/import`):**
  - Nhập: `tên nguyên liệu`, `danh mục (INGREDIENT)`, `đơn vị (kg, ổ, quả...)`, `số lượng nhập`, **`tổng tiền chi (totalCost)`** (tự tính `unitCost = totalCost / quantity`), `ngưỡng cảnh báo hết`.
  - Tùy chọn **Ghi sổ chi (`recordExpense = true`, mặc định bật):** chọn `fundId` (`CASH` hoặc `BANK`) -> Backend khóa quỹ (`PESSIMISTIC_WRITE`), kiểm tra đủ số dư, trừ tiền quỹ, tạo phiếu `EXPENSE` trong `ledger_transactions`, cộng `current_qty` & `total_imported_qty` & `total_spent_amount` trên `ingredients`, và lưu `ingredient_movements` (`IMPORT`, gắn `ref_ledger_id`).
  - Nếu tắt `recordExpense` (nhập tồn đầu kỳ): chỉ cộng số lượng, không trừ quỹ.
- **Luồng 2 — Theo dõi tiêu hao trong ngày (2 cách linh hoạt):**
  1. **Kiểm kê cuối ngày (`POST /api/v1/ingredients/{id}/stock-count`):** Nhập số lượng còn lại thực tế (ví dụ nhập `10 kg`, cuối ngày cân còn `2 kg` -> hệ thống tự tính `delta = -8 kg`, cộng `8 kg` vào `total_used_qty`, lưu `STOCK_COUNT`).
  2. **Xuất dùng / Hủy bỏ (`POST /api/v1/ingredients/{id}/usage`):** Trừ nhanh một lượng nguyên liệu xuất dùng hoặc bị hỏng trong ngày (`USAGE` / `WASTE`).
- **Phân trang (`GET`):**
  - `GET /api/v1/ingredients` -> **`PageResponse<IngredientResponse>`** (lọc `categoryId`, `lowStockOnly`, `keyword`).
  - `GET /api/v1/ingredients/{id}/movements` -> **`PageResponse<IngredientMovementResponse>`** (nhật ký nhập/kiểm kê nhiều ngày).

---

## 3. Kế Hoạch Triển Khai Chi Tiết Theo Từng Tầng

### Bước 1: Database Migration (`BE/src/main/resources/db/migration/V3__separate_ingredients.sql`)
- Tạo bảng **`ingredients`** (`UUIDv7` PK, `category_id` FK -> `categories`, `name`, `unit`, `current_qty`, `total_imported_qty`, `total_used_qty`, `total_spent_amount`, `last_unit_cost`, `low_stock_threshold`, `is_active`, `version`, `created_at`, `updated_at`).
- Tạo bảng **`ingredient_movements`** (`UUIDv7` PK, `ingredient_id` FK -> `ingredients`, `movement_type` `IN ('IMPORT','USAGE','STOCK_COUNT','WASTE')`, `quantity_delta`, `qty_after`, `total_cost`, `unit_cost`, `ref_ledger_id` FK -> `ledger_transactions`, `note`, `created_by`, `created_at`).
- Tạo index đầy đủ cho các cột FK + `uq_ingredients_name_unit_lower`.
- **Di chuyển dữ liệu cũ an toàn:** Copy các dòng `product_kind = 'INGREDIENT'` hiện có từ `products` sang `ingredients` và xóa khỏi `products` nếu chưa dính `order_items` / `inventory_movements`.

### Bước 2: Backend Module `module/ingredient` (Tuân thủ `AGENTS.md`)
- **`common/constant/IngredientMovementType.java`**: `IMPORT`, `USAGE`, `STOCK_COUNT`, `WASTE`.
- **`entity/` & `repository/`**:
  - `Ingredient`, `IngredientMovement`.
  - `IngredientRepository` (có `@EntityGraph(attributePaths = "category")` cho `findAll` và `@Lock(PESSIMISTIC_WRITE)` `findByIdForUpdate` với `lock.timeout = 5000`).
  - `IngredientMovementRepository` (`Page<IngredientMovement> findByIngredientId(...)`).
- **`dto/` & `mapper/`**:
  - Request DTOs: `CreateIngredientRequest`, `UpdateIngredientRequest`, `ImportIngredientRequest`, `StockCountIngredientRequest`, `RecordIngredientUsageRequest` (kèm `@DecimalMin`, `@NotNull`, `@NotBlank`).
  - Response DTOs: `IngredientResponse` (kèm cờ `lowStock`), `IngredientMovementResponse`.
- **`validation/` (Gom 1 cặp Interface + Impl)**:
  - `IngredientValidation` + `IngredientValidationImpl`: kiểm tra trùng `(name, unit)`, category phải thuộc `INGREDIENT` & đang `active`, kiểm tra `fund` đủ số dư khi `recordExpense = true`, kiểm tra xuất/kiểm kê không âm.
- **`service/` (`IngredientService` + `IngredientServiceImpl`)**:
  - Thứ tự lock chống deadlock khi `import`: **`ingredients` -> `funds`** (`@Transactional(rollbackFor = Exception.class)`).
  - Tạo phiếu `EXPENSE` trực tiếp qua `LedgerTransactionRepository` + trừ `Fund.balance` + lưu `balanceAfter` + gắn `refLedgerId` vào `IngredientMovement`.
- **`controller/IngredientController.java` (Zero logic)**:
  - `@PreAuthorize("hasRole('ADMIN')")`, `/api/v1/ingredients`:
    - `GET /api/v1/ingredients` (phân trang `PageResponse`)
    - `GET /api/v1/ingredients/{id}`
    - `GET /api/v1/ingredients/{id}/movements` (phân trang `PageResponse`)
    - `POST /api/v1/ingredients` (tạo mới + tùy chọn nhập lô đầu & ghi sổ chi)
    - `PUT /api/v1/ingredients/{id}` (sửa thông tin/ngưỡng)
    - `POST /api/v1/ingredients/{id}/import` (nhập thêm lô mới + ghi sổ chi)
    - `POST /api/v1/ingredients/{id}/stock-count` (kiểm kê cuối ngày)
    - `POST /api/v1/ingredients/{id}/usage` (xuất dùng / hao hụt)
    - `DELETE /api/v1/ingredients/{id}` (ngừng theo dõi `is_active = false`)

### Bước 3: Tinh gọn `Product`, `Ledger` & `Dashboard`
- **`ProductServiceImpl` & `CreateProductRequest`:** Mặc định `trackInventory = false`, `costPrice = 0`, `initialImportedQty = 0` khi tạo món bán tại quầy; chỉ nhận `MENU_ITEM`.
- **`LedgerServiceImpl`:** Xóa bỏ luồng gắn `importItems` tạm ở phiếu Chi tay cũ (hoặc giữ tối giản), vì việc nhập nguyên liệu + ghi sổ chi đã thực hiện trực tiếp 1 chạm tại `IngredientService`.
- **`ReportServiceImpl` (`DashboardReportResponse`):** Bổ sung danh sách `lowStockIngredients` bên cạnh `lowStockProducts` để chủ quán thấy cảnh báo hết thịt/vỏ bánh ngay trên Dashboard.

### Bước 4: Cập nhật Frontend (`FE/`)
- **Tách riêng 2 mục điều hướng / màn hình rõ ràng:**
  - `/menu` (**Thực đơn** — thay cho `Món & Kho` cũ): Form gọn chỉ có Danh mục (`MENU_ITEM`), Tên món, Mã SKU, Giá bán, Đơn vị (`ổ`/`ly`), và checkbox *"Theo dõi số lượng tồn (cho đồ đóng chai)"*. Input số lượng dùng số nguyên `step="1"`.
  - `/ingredients` (**Nguyên liệu**):
    - Form **Nhập mua nguyên liệu** trực quan: Tên/Chọn nguyên liệu, Số lượng (`step="0.001"` cho `kg`), Tổng tiền chi (`1.000.000 ₫` -> hiện preview đơn giá `100.000 ₫/kg`), chọn Quỹ chi (`Tiền mặt` / `Ngân hàng`) + tích mặc định *"Tự động ghi phiếu Chi vào Sổ quỹ"*.
    - Bảng danh sách Nguyên liệu: hiện rõ **Tồn hiện tại**, **Tổng đã nhập**, **Đã dùng**, **Tổng tiền đã chi**, badge **Sắp hết**, và 3 nút thao tác nhanh: **+ Nhập mua**, **Kiểm kê cuối ngày**, **Lịch sử**.
- **Sửa `AppShell.tsx` & `App.tsx`:** Giữ bottom nav mobile gọn `<= 5` mục (hoặc tách sub-tab rõ ràng trong Kho/Nguyên liệu & Thực đơn) theo chuẩn `ui-ux-pro-max`.
- **Cập nhật `DashboardPage.tsx`:** Hiện thêm khối **Cảnh báo Nguyên liệu sắp hết**.

### Bước 5: Kiểm thử & Nghiệm thu
- Viết `Path2bIngredientIntegrationTest.java` kiểm chứng:
  - Tạo nguyên liệu nhập `10 kg = 1.000.000₫` trả từ `CASH` -> trừ đúng `1.000.000₫` quỹ `CASH` + tạo 1 phiếu `EXPENSE` trong `ledger_transactions` + `currentQty = 10`.
  - Kiểm kê cuối ngày còn `2.5 kg` -> `totalUsedQty = 7.5 kg`, `currentQty = 2.5 kg`.
  - Xuất dùng / hủy bỏ quá tồn -> trả `400 BUSINESS_RULE_VIOLATION`.
  - Phân trang `GET /ingredients` và `GET /ingredients/{id}/movements`.
- Chạy `mvnw test` (BE) và `npm run build` (FE), sau đó restart BE Local/Docker để Flyway chạy `V3__separate_ingredients.sql`.
