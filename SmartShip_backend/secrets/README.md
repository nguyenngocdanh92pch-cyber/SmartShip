# Thư mục `secrets/` — Hướng dẫn lấy các file Credentials

Thư mục này chứa 2 file khóa xác thực (Service Account JSON) của **Firebase** và **Google Cloud Storage**, được Docker Compose mount ở chế độ **chỉ đọc (`:ro`)** vào đường dẫn `/run/secrets/` bên trong container.

> **Bảo mật:** Toàn bộ file trong thư mục này (trừ `README.md`) đều đã được chặn trong `.gitignore`. **TUYỆT ĐỐI không commit** các file `.json` lên Git và không copy chúng vào `src/main/resources/` (sẽ bị Maven đóng gói vào file `.jar`).

---

## 1. Lấy file `firebase-config.json` (dùng cho `notification-service`)

File này giúp `notification-service` gửi thông báo đẩy (Push Notification) qua Firebase Cloud Messaging (FCM).

**Các bước thực hiện:**
1. Truy cập **Firebase Console**: https://console.firebase.google.com/
2. Chọn project SmartShip của bạn (hoặc nhấn **Add project** nếu chưa có).
3. Ở menu bên trái, nhấn vào biểu tượng **bánh răng (⚙️)** cạnh mục *Project Overview* -> chọn **Project settings**.
4. Chuyển sang tab **Service accounts**.
5. Ở mục *Firebase Admin SDK*, chọn ngôn ngữ **Java** (tùy chọn) -> nhấn nút **Generate new private key** -> xác nhận **Generate key**.
6. Trình duyệt sẽ tải về một file `.json` (dạng `<project-name>-firebase-adminsdk-xxxxx.json`).
7. **Đổi tên** file vừa tải thành đúng:
   ```text
   secrets/firebase-config.json
   ```

---

## 2. Lấy file `gcp-service-account.json` (dùng cho `user-service` & `shipment-service`)

File này giúp `user-service` (upload ảnh đại diện/hồ sơ vào `users/...`) và `shipment-service` (upload ảnh kiện hàng vào `packages/...`) tải ảnh lên Google Cloud Storage (GCS).

**Các bước thực hiện:**
1. Truy cập **Google Cloud Console**: https://console.cloud.google.com/
2. Chọn đúng Project ở thanh trên cùng (khớp với `GCP_PROJECT_ID` trong `.env`, ví dụ `smartship-backend`).
3. **Tạo Bucket (nếu chưa có):**
   - Vào menu **Cloud Storage -> Buckets -> Create**.
   - Đặt tên bucket (khớp với `GCP_USER_BUCKET` và `GCP_SHIPMENT_BUCKET` trong `.env`, ví dụ `smartship-shipment-danh`).
   - Nếu cần hiển thị ảnh qua public URL, trong tab **Permissions** của bucket cấp quyền **Storage Object Viewer** cho `allUsers` *(chỉ nên dùng cho ảnh công khai; ảnh KYC nhạy cảm nên dùng Signed URL trên production)*.
4. **Tạo Service Account & tải Key JSON:**
   - Vào menu **IAM & Admin -> Service Accounts**.
   - Nhấn **+ Create Service Account** (hoặc chọn Service Account sẵn có):
     - Đặt tên (vd: `smartship-storage-sa`) -> nhấn **Create and Continue**.
     - Ở bước **Grant this service account access to project**, chọn Role: **Storage Object Admin** (`roles/storage.objectAdmin`) -> nhấn **Continue -> Done**.
   - Nhấn vào email của Service Account vừa tạo -> chuyển sang tab **Keys**.
   - Nhấn **Add Key -> Create new key** -> chọn định dạng **JSON** -> nhấn **Create**.
5. File `.json` sẽ tự động tải về máy. **Đổi tên** và đặt đúng vị trí:
   ```text
   secrets/gcp-service-account.json
   ```

---

## 3. Kiểm tra cấu trúc cuối cùng

Sau khi hoàn tất, thư mục `secrets/` phải có đủ 2 file sau:

```text
SmartShip_backend/
└── secrets/
    ├── README.md
    ├── firebase-config.json
    └── gcp-service-account.json
```

Sau đó kiểm tra lại trong file `.env` ở thư mục gốc:
- Khi chạy bằng **Docker Compose**: giữ nguyên
  ```env
  GOOGLE_APPLICATION_CREDENTIALS=/run/secrets/gcp-service-account.json
  FIREBASE_CREDENTIALS_PATH=/run/secrets/firebase-config.json
  ```
- Khi chạy thủ công từng service bằng **IntelliJ / IDE ngoài Docker**: đổi sang đường dẫn tương đối trên máy local
  ```env
  GOOGLE_APPLICATION_CREDENTIALS=./secrets/gcp-service-account.json
  FIREBASE_CREDENTIALS_PATH=./secrets/firebase-config.json
  ```
