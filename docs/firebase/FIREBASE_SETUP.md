# Hướng dẫn cấu hình Firebase cho CampusShare (Phương án B)

Dự án đã tích hợp sẵn **Firebase Authentication + Cloud Firestore (Offline Persistence + Realtime Sync) + Firebase Storage** trong mã nguồn (`com.example.baocaocuoiky.data.remote`).

## 1. Cấu trúc dữ liệu trên Cloud Firestore
- `users/{userId}`: Hồ sơ sinh viên, Điểm Sống Xanh, `role` (`STUDENT`/`ADMIN`), `isLocked` (không lưu mật khẩu thô).
- `categories/{categoryId}`: 4 danh mục đồ dùng (`books`, `tech`, `dorm`, `study`).
- `posts/{postId}`: Bài đăng cho tặng / trao đổi, danh sách `imageUrls` (HTTPS từ Storage), `hiddenBy`, `hiddenFromStatus`.
- `requests/{requestId}`: Yêu cầu nhận đồ (`PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`).
- `favorites/{userId}`: Danh sách `postIds` yêu thích độc lập theo từng tài khoản.
- `green_point_transactions/{eventKey}`: Nhật ký chống cộng điểm trùng (`CREATE_POST_{postId}`, `ACCEPT_REQUEST_{postId}`).

## 2. Các bước kích hoạt đồng bộ nhiều thiết bị (3 phút)
1. Truy cập [Firebase Console](https://console.firebase.google.com/) → **Create project** (`CampusShare-UTE`).
2. Chọn **Add app → Android**, nhập đúng Android package name:
   - `com.example.baocaocuoiky`
3. Tải file `google-services.json` và chép vào đúng đường dẫn:
   - `app/google-services.json`
   *(File `app/build.gradle.kts` đã cấu hình tự động kích hoạt plugin `com.google.gms.google-services` ngay khi phát hiện `app/google-services.json`.)*
4. Trên Firebase Console, bật 3 dịch vụ:
   - **Authentication** → Sign-in method → bật **Email/Password**.
   - **Firestore Database** → Create database (chọn khu vực `asia-southeast1`) → dán rules từ `docs/firebase/firestore.rules`.
   - **Storage** → Get started → dán rules từ `docs/firebase/storage.rules`.
5. Build lại ứng dụng (`.\gradlew.bat :app:assembleDebug`) và cài lên **2 điện thoại / 2 máy ảo**:
   - Lần chạy đầu tiên, `FirebaseSyncManager` tự động nạp dữ liệu mẫu ban đầu lên Firestore nếu `categories` đang trống.
   - Máy A đăng bài / duyệt yêu cầu → Máy B nhận cập nhật realtime ngay lập tức qua Firestore Snapshot Listener.

## 3. Chế độ chạy không cần `google-services.json`
Nếu mở mã nguồn khi chưa chép `app/google-services.json`, ứng dụng vẫn build thành công và chạy mượt ở chế độ local fallback mà không bị crash.
