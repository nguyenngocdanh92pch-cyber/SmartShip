# SmartShip Backend — Data Seed

Thư mục này chứa bộ dữ liệu mẫu đầy đủ và **idempotent** (chạy lại nhiều lần không bị lỗi trùng lặp) cho toàn bộ **5 database** (PostgreSQL Core, PostgreSQL Vector/pgvector, MongoDB) để bất kỳ ai clone repo về đều có thể test ngay mọi API trên Swagger hoặc Frontend.

---

## 1. Cách chạy (1 lệnh duy nhất)

Đảm bảo Docker Compose đã khởi chạy xong toàn bộ container (`docker compose up -d`), sau đó chạy tại thư mục gốc `SmartShip_backend/`:

- **Windows PowerShell (Terminal mặc định):**
  ```powershell
  .\data-seed\run-seed.ps1
  ```
- **Linux / macOS / Git Bash:**
  ```bash
  chmod +x ./data-seed/run-seed.sh
  ./data-seed/run-seed.sh
  ```

---

## 2. Danh sách Tài khoản Demo (đủ mọi Role & Trạng thái)

Tất cả tài khoản mẫu dùng chung mật khẩu: **`SmartShip@123`**

| User ID | Số điện thoại | Mật khẩu | Role | Trạng thái | Kịch bản test gợi ý |
|---:|---|---|---|---|---|
| `101` | `0901000001` | `SmartShip@123` | `ADMIN` | `ACTIVE` | Quản trị toàn hệ thống: duyệt tài xế (`105`), quản lý voucher, settings, dashboard, RAG knowledge, promotions |
| `102` | `0902000001` | `SmartShip@123` | `SENDER` | `ACTIVE` | Khách hàng hạng **DIAMOND** (25.000 điểm). Có đơn `101` (chờ thanh toán), `105` (đã giao, chưa đánh giá -> test `POST /shipments/105/rate`) |
| `103` | `0902000002` | `SmartShip@123` | `SENDER` | `ACTIVE` | Khách hàng hạng **SILVER** (3.200 điểm). Dùng test chống IDOR (gọi `GET /shipments/101` của user `102` -> bị chặn `403`) |
| `104` | `0903000001` | `SmartShip@123` | `DRIVER` | `ACTIVE` | Tài xế đã duyệt, ví có **250.000đ** (test rút tiền), đang giữ đơn `103` (`ACCEPTED`) & `104` (`PICKED_UP`), có thể nhận đơn `102` (`PENDING`) |
| `105` | `0903000002` | `SmartShip@123` | `DRIVER` | `PENDING` | Tài xế chờ duyệt: test đăng nhập bị chặn `403 ACCOUNT_PENDING`, sau đó dùng Admin gọi `PUT /users/admin/drivers/105/approve` |
| `106` | `0903000003` | `SmartShip@123` | `DRIVER` | `LOCKED` | Tài xế bị khóa: test đăng nhập bị chặn `403 ACCOUNT_LOCKED` |

---

## 3. Dữ liệu mẫu khác được nạp sẵn

- **Bảng giá (`system_settings`):** `base_fare=18000`, `min_fare=20000`, `price_per_km=12000`, phụ thu giờ cao điểm `15%`, ngày lễ `20%`, hệ số xe máy/ô tô/van/tải.
- **Vouchers (`vouchers`):**
  - `WELCOME15K` (giảm 15.000đ — đang hoạt động)
  - `SMARTSHIP30` (giảm 30.000đ — đang hoạt động)
  - `EXPIRED2025` (đã hết hạn — dùng test validation từ chối)
  - `SOLDOUT10K` (đã hết 5/5 lượt — dùng test validation từ chối)
- **Đơn hàng (`shipments` `101`–`106`):** Đủ các trạng thái `WAITING_PAYMENT`, `PENDING`, `ACCEPTED`, `PICKED_UP`, `DELIVERED` (chưa đánh giá & đã đánh giá 5 sao) kèm tọa độ PostGIS chuẩn TP.HCM và `package_images`.
- **Ví tài xế & Giao dịch (`driver_wallet`, `wallet_transaction`):** Tài xế `104` có số dư `250.000đ` và lịch sử thưởng/rút tiền.
- **Thông báo & Chiến dịch (`notification_logs`, `campaign_history`):** Thông báo chưa đọc/đã đọc cho user `102`, `103`, `104`.
- **Vị trí GPS MongoDB (`driver_locations`):** 3 điểm GPS gần đây của tài xế `104` tại Quận 1, TP.HCM.
- **Chatbot RAG (`smartship_knowledge` + `vector_store`):** 4 bộ tri thức SmartShip (bảng giá, tích điểm, duyệt tài xế, thanh toán/hủy đơn) được nạp tự động qua `POST /chatbot/knowledge` để sinh sẵn embedding pgvector.
