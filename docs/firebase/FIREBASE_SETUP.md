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

## 4. Khắc phục đăng ký lỗi PERMISSION_DENIED (không mở Rules công khai)

Đăng ký trên Android tạo tài khoản Firebase Authentication trước, sau đó dùng **một Firestore write batch** để tạo đồng thời `users/{uid}`, `publicProfiles/{uid}` và `studentIds/{MSSV}`. Các Rules trong repo cho phép thao tác này **trước khi email được xác minh**, nhưng chỉ đối với UID của chính người đăng ký, email sinh viên và MSSV hợp lệ. Không sửa Rules thành `allow read, write: if true`.

Nếu ứng dụng báo `PERMISSION_DENIED: Missing or insufficient permissions`:

1. Kiểm tra dự án Firebase đang mở có ID `campusshare-ute`, trùng với `app/google-services.json`. Trong **Firestore Database → Rules**, đối chiếu với `docs/firebase/firestore.rules`. Code trên GitHub **không tự triển khai Rules**. Sau khi chạy bộ Emulator Rules tests, triển khai đúng dự án:
   ```powershell
   firebase login
   firebase deploy --project campusshare-ute --only firestore:rules
   ```
   Hoặc dán chính xác nội dung Rules từ repo vào Firebase Console và chọn **Publish**.
2. Trong **Authentication → Users**, tìm email đang thử. Nếu đã tồn tại, hãy **đăng nhập / quên mật khẩu** thay vì tiếp tục đăng ký lại. Xóa document Firestore không xóa tài khoản Authentication. Chỉ xóa tài khoản Auth nếu đây là tài khoản thử nghiệm do bạn sở hữu và thật sự muốn tạo lại.
3. Nếu đã chủ động xóa tài khoản thử nghiệm, kiểm tra **Firestore Database → Data → studentIds → {MSSV}**. Chỉ khi xác minh bản ghi giữ chỗ này thuộc UID cũ đã xóa, quản trị viên mới xóa **đúng một reservation đó**. Không xóa toàn bộ collection `studentIds` vì nó bảo vệ MSSV của những người dùng khác. Cũng kiểm tra `users/{uid}` và `publicProfiles/{uid}` cũ nếu thực hiện quy trình reset test.
4. Kiểm tra **Logcat** với tag `FirebaseSyncManager` nếu vẫn thất bại. `PERMISSION_DENIED` cũng có thể xuất hiện vì Rules đang triển khai khác với Rules trong repo; thông báo trên Android không thể xác định chính xác nhánh Rules bị từ chối.

Kiểm thử trước khi deploy trên **Firestore Emulator**:

```powershell
npm --prefix rules-tests install
firebase emulators:exec --project demo-campusshare-p0-test --only firestore "npm --prefix rules-tests test"
```

Lưu ý: GitHub code/Rules sửa xong không thay đổi dữ liệu Authentication/Firestore đã tồn tại và không tự phát hành Rules lên Firebase Console.
