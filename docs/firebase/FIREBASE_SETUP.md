# Hướng dẫn cấu hình Firebase cho CampusShare (Phương án B)

Dự án đã tích hợp sẵn **Firebase Authentication + Cloud Firestore (Offline Persistence + Realtime Sync) + Firebase Storage** trong mã nguồn (`com.example.baocaocuoiky.data.remote`).

## 1. Cấu trúc dữ liệu trên Cloud Firestore
- `users/{userId}`: Hồ sơ riêng tư, Điểm Sống Xanh, `role` (`STUDENT`/`ADMIN`), `isLocked` — chỉ chủ tài khoản hoặc Admin được đọc, người dùng không được tự sửa điểm/quyền.
- `publicProfiles/{userId}`: Hồ sơ công khai (tên hiển thị, lớp, ảnh đại diện, Điểm Sống Xanh; không chứa email/SĐT/Zalo).
- `categories/{categoryId}`: 4 danh mục đồ dùng (`books`, `tech`, `dorm`, `study`), tự động seed khi Admin kết nối lần đầu.
- `posts/{postId}`: Bài đăng cho tặng / trao đổi, danh sách `imageUrls` (HTTPS từ Storage), `hiddenBy`, `hiddenFromStatus`, `acceptedRequestId` (không lưu SĐT công khai).
- `requests/{requestId}`: Yêu cầu nhận đồ với ID xác định `req_{postId}_{requesterUid}` (`PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`).
- `contactShares/{requestId}`: Thông tin liên hệ chỉ chia sẻ cho 2 bên khi yêu cầu được `ACCEPTED`.
- `favorites/{userId}`: Danh sách `postIds` yêu thích cập nhật nguyên tử bằng `arrayUnion` / `arrayRemove`.
- `green_point_transactions/{eventKey}`: Nhật ký chống cộng điểm trùng (`CREATE_POST_{postId}`, `ACCEPT_REQUEST_{postId}`).

## 2. Triển khai Rules & Indexes bằng Firebase CLI
Dự án đã có sẵn `firebase.json`, `docs/firebase/firestore.rules`, `docs/firebase/firestore.indexes.json` và `docs/firebase/storage.rules`:
```bash
firebase deploy --only firestore:rules,firestore:indexes,storage
```

## 2. Các bước kích hoạt đồng bộ nhiều thiết bị (3 phút)
1. Truy cập [Firebase Console](https://console.firebase.google.com/) → **Create project** (`CampusShare-UTE`).
2. Chọn **Add app → Android**, nhập đúng Android package name:
   - `com.example.baocaocuoiky`
3. Tải file `google-services.json` và chép vào đúng đường dẫn:
   - `app/google-services.json`
   *(Mặc định Gradle chọn Firebase và yêu cầu `google-services.json` hợp lệ. Muốn chạy demo local phải chỉ rõ cờ `-PcampusshareBackend=local`.)*
4. Trên Firebase Console, bật 3 dịch vụ:
   - **Authentication** → Sign-in method → bật **Email/Password**.
   - **Firestore Database** → Create database (chọn khu vực `asia-southeast1`) → dán rules từ `docs/firebase/firestore.rules`.
   - **Storage** → Get started → dán rules từ `docs/firebase/storage.rules`.
5. Build lại ứng dụng (`.\gradlew.bat :app:assembleDebug`) và cài lên **2 điện thoại / 2 máy ảo**:
   - Lần chạy đầu tiên, `FirebaseSyncManager` tự động nạp dữ liệu mẫu ban đầu lên Firestore nếu `categories` đang trống.
   - Máy A đăng bài / duyệt yêu cầu → Máy B nhận cập nhật realtime ngay lập tức qua Firestore Snapshot Listener.

## 3. Chế độ chạy không cần `google-services.json`
Nếu không có `app/google-services.json`, build mặc định sẽ **thất bại có chủ đích**. Chỉ chạy bản demo Local bằng:

```powershell
.\gradlew.bat :app:assembleDebug -PcampusshareBackend=local
```

Để chạy Firebase thực tế (mặc định), thêm `app/google-services.json` và dùng:

```powershell
.\gradlew.bat :app:assembleDebug -PcampusshareBackend=firebase
```

**Bắt buộc triển khai Rules trước khi kiểm thử:** `firebase deploy --only firestore:rules,firestore:indexes,storage` trên project thử nghiệm. Đăng ký mới phải tạo đồng thời `users`, `publicProfiles`, `studentIds`. Ảnh Storage được tải về qua URL có token: Rules Storage không thu hồi quyền truy cập của người đã biết URL. Đối với yêu cầu bảo mật ảnh ẩn tuyệt đối, cần thay bằng tải ảnh qua Firebase Storage SDK hoặc backend cấp quyền truy cập ngắn hạn.
