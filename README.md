# P-Bread — Hệ thống Quản lý Bán hàng & Dòng tiền Quán Bánh Mì

**P-Bread** là ứng dụng web giúp chủ quán và nhân viên quản lý toàn diện hoạt động bán bánh mì tại quầy và trên các ứng dụng giao đồ ăn (ShopeeFood, GrabFood, BeFood...), kiểm soát chặt chẽ dòng tiền **3 quỹ**, số lượng hàng bán/nguyên liệu nhập và tự động xác nhận chuyển khoản qua **VietQR động**.

## Tính năng cốt lõi (v1)

- **Phân quyền đơn giản (`OWNER` & `STAFF`):** Chủ quán toàn quyền quản trị và xem lợi nhuận; nhân viên tạo đơn, tạo QR, xem biên lai và ghi nhận thu/chi cơ bản.
- **Danh mục & Sản phẩm / Nguyên liệu (CRUD):** Quản lý món bán và nguyên liệu nhập (vỏ bánh `ổ`, thịt `kg`, pate `kg`...) kèm số lượng nhập, tồn, đã bán và cảnh báo sắp hết.
- **Danh mục Kênh bán bên thứ 3 (CRUD):** Cấu hình Tại quầy, ShopeeFood, GrabFood... kèm `% chiết khấu` và form nhập nhanh khi nổ đơn.
- **Tạo đơn, Biên lai & VietQR theo đơn:** Sinh VietQR động gắn mã đơn; tích hợp Webhook ngân hàng (SePay/Casso) tự xác nhận thanh toán `PENDING -> PAID`.
- **Sổ Thu / Chi & Hạch toán 3 Quỹ:** Tách rõ `CASH` (tiền mặt tại két), `BANK` (ngân hàng) và `APP_WALLET` (quỹ chờ đối soát theo từng app), hỗ trợ tất toán ví app về ngân hàng không tính trùng doanh thu.
- **Đối soát & Báo cáo:** Import CSV/Excel đối soát cuối ngày từ Shopee/Grab và Dashboard thống kê doanh thu gộp/ròng, chi phí, lợi nhuận.

## Tech Stack

| Lớp | Công nghệ | Triển khai |
| :--- | :--- | :--- |
| **Frontend (`FE/`)** | React + TypeScript, Vite, TailwindCSS, TanStack Query | Vercel |
| **Backend (`BE/`)** | Java 21, Spring Boot 3, Spring Security (JWT), JPA, Flyway | Docker (Render / Railway / VPS) |
| **Database** | PostgreSQL 16 | Neon / Supabase |
| **CI/CD** | GitHub Actions | Tự động kiểm tra PR & deploy nhánh `main` |

## Cấu trúc Thư mục

```text
P-Bread/
├── FE/                      # Frontend (React + TypeScript)
├── BE/                      # Backend (Java Spring Boot)
├── docs/
│   ├── PROJECT_PLAN.md      # Kế hoạch dự án, yêu cầu chức năng & lộ trình
│   └── DATABASE_DESIGN.md   # Thiết kế CSDL (Logical -> Conceptual -> Physical PostgreSQL)
├── AGENTS.md                # Quy chuẩn code, kiến trúc phân tầng & quy tắc AI/Plugin
└── README.md
```

## Tài liệu dự án

- [Kế hoạch dự án & Bộ yêu cầu (`docs/PROJECT_PLAN.md`)](./docs/PROJECT_PLAN.md)
- [Quy chuẩn Code & Kiến trúc (`AGENTS.md`)](./AGENTS.md)
