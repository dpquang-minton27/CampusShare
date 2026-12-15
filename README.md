> **Bản bàn giao Nhóm 10** dùng nhánh `codex/campusshare-final-submission-20261215`. Xem [ma trận nghiệm thu](docs/submission/MANUAL_TEST_MATRIX.md) và [đối chiếu Git](docs/submission/SOURCE_AUDIT.md). Bản SQLite cá nhân nằm ở nhánh riêng. Tài khoản demo bên dưới chỉ dùng cho Debug local.

# CampusShare — Ứng dụng Trao đổi và Cho tặng Đồ dùng Sinh viên

Ứng dụng di động **Native Android (Kotlin + XML)** thuộc đồ án cuối kỳ học phần **Lập trình trên Thiết bị Di động (126LTTD01)** — Khoa Công nghệ Số, Trường Đại học Sư phạm Kỹ thuật – Đại học Đà Nẵng.

- **Giảng viên hướng dẫn:** ThS. Đỗ Phú Huy
- **Nhóm thực hiện:** Nhóm 10
  - **Nguyễn Tấn Thắng** (Nhóm trưởng) — MSV: `2415141122119` — Chi tiết bài đăng, Yêu thích, Yêu cầu nhận/duyệt đồ, Liên hệ Zalo, Kiểm thử JUnit
  - **Nguyễn Vương Trọng** — MSV: `2415053122143` — Trang chủ, Tìm kiếm & Lọc 5 tiêu chí, Đăng tin, Chỉnh sửa tin, Bài đăng của tôi
  - **Dương Phước Quang** — MSV: `2415053122131` — Tầng Data (`SessionRepository`, `AppDataStore`, `SessionManager`, `ProfileLocalStore`), Xác thực, Hồ sơ cá nhân, Quản trị Admin

---

## 1. Kiến trúc & Công nghệ

- **Nền tảng:** Android (`minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`), Kotlin, Java 11, Gradle Kotlin DSL.
- **Kiến trúc:** **MVVM (Model – View – ViewModel) + Repository Pattern** với luồng dữ liệu một chiều:
  `UI (Activity / Fragment / Adapter) → ViewModel (LiveData) → Repository → Firebase hoặc AppDataStore`
- **Giao diện:** Material Design 3, XML Layout, **View Binding 100%** (không sử dụng `findViewById`), Glide 4.16.0.
- **Lưu trữ dữ liệu & Đồng bộ nhiều thiết bị (Phương án B):** Tích hợp **Firebase Authentication + Cloud Firestore (bật Offline Persistence + Realtime Sync) + Firebase Storage** (`data/remote/`), chế độ local chỉ được chọn tường minh bằng `-PcampusshareBackend=local` cho Debug, không tự fallback khi Firebase lỗi. Kèm bộ Security Rules (`docs/firebase/firestore.rules`, `docs/firebase/storage.rules`, `docs/firebase/FIREBASE_SETUP.md`) và lược đồ SQL tham chiếu (`docs/database/schema.sql`, `docs/database/seed.sql`).
- **Gói mã nguồn chính (`com.example.baocaocuoiky`):**
  - `data/model`: `User`, `Post` (`PostType`, `PostStatus`), `ExchangeRequest` (`RequestStatus`, `ContactInfo`)
  - `data/local`: `AppDataStore`, `SessionManager`, `ProfileLocalStore`
  - `data/remote`: `FirebaseSyncManager`, `FirebaseAuthService`, `FirebaseStorageService`
  - `data/repository`: `SessionRepository`, `UserRepository`, `PostRepository`, `RequestRepository`
  - `ui/auth`: `LoginActivity`, `RegisterActivity`, `ForgotPasswordActivity` (+ ViewModels)
  - `ui/home`: `HomeFragment`, `SearchFragment`, `CreatePostActivity`, `EditPostActivity`, `MyPostsActivity` (+ ViewModels & Adapters)
  - `ui/detail`: `PostDetailActivity`, `FavoritesFragment`, `RequestsActivity`, `PostRequestsActivity`, `ContactBottomSheet` (+ ViewModels & Adapters)
  - `ui/profile`: `ProfileFragment`, `EditProfileActivity` (+ ViewModels)
  - `ui/admin`: `AdminDashboardActivity`, `AdminPostDetailActivity` (+ ViewModels & Adapters)

---

## 2. Hướng dẫn Cài đặt & Chạy ứng dụng

### Yêu cầu môi trường
- **Android Studio** (bản mới nhất hỗ trợ AGP 9.x & Gradle 9.x)
- **JDK 21** (khuyến nghị chọn **Embedded JDK 21** trong *Settings → Build, Execution, Deployment → Build Tools → Gradle*)
- **Android SDK Platform 36**, Platform Tools, Gradle Wrapper 9.6.0 và thiết bị Android API 24 trở lên. Với Firebase Emulator, cần Node.js 22+, npm và JDK 21.

### Các bước chạy trên Android Studio
1. Giải nén source ZIP hoặc chạy `git clone -b codex/campusshare-final-submission-20261215 https://github.com/dpquang-minton27/CampusShare.git`.
2. Mở Android Studio → chọn **File → Open** → chọn thư mục dự án chứa tệp `settings.gradle.kts`.
3. `app/google-services.json` đã chứa cấu hình Android client cho project `campusshare-ute`, application ID `com.example.baocaocuoiky`. Khi cần xác minh cấu hình và quyền truy cập, xem [Firebase setup](docs/firebase/FIREBASE_SETUP.md).
4. Chờ **Gradle Sync** hoàn tất, chọn máy ảo Emulator (hoặc thiết bị Android qua USB Debugging) và nhấn **Run ▶**.

### Các lệnh Gradle (Windows PowerShell)
```powershell
# Kiểm thử nghiệp vụ local
.\gradlew.bat -PcampusshareBackend=local :app:testDebugUnitTest

# APK, lint và AAB của cùng bản Firebase
.\gradlew.bat -PcampusshareBackend=firebase :app:assembleDebug :app:lintDebug :app:bundleDebug

# Rules trên Firestore Emulator cô lập
npm --prefix rules-tests ci --no-audit --no-fund
npx --yes firebase-tools@14 emulators:exec --project demo-campusshare-p0-test --only firestore,storage "npm --prefix rules-tests test"
```
- APK đầu ra: `app/build/outputs/apk/debug/app-debug.apk`
- AAB đầu ra: `app/build/outputs/bundle/debug/app-debug.aab` (để xuất bản Release có ký số, dùng **Build → Generate Signed App Bundle / APK...** trong Android Studio).
- Cài APK bằng `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Kiểm tra `adb devices` trước khi cài. AAB dùng cho đóng gói, còn APK dùng để cài trực tiếp.
- Gradle cần JDK 21 và Android SDK Platform 36. Đặt `ANDROID_HOME` tới SDK hoặc dùng `sdk.dir` trong `local.properties` của máy.
- Firebase cần tài khoản sinh viên thật dùng email `@sv.ute.udn.vn` đã xác minh. Nếu chưa nhận thư, kiểm tra mục Junk/Other của Outlook và đăng nhập lại để gửi lại liên kết. Quản trị viên do chủ project cấp quyền.
- Nếu upload ảnh thất bại, kiểm tra kết nối, kích thước ảnh, quyền Storage và tình trạng bucket với chủ project. Xem ma trận nghiệm thu trước khi xác nhận đồng bộ Internet trên hai điện thoại.

---

## 3. Tài khoản Demo tích hợp sẵn (Student & Admin)

| Vai trò | Email đăng nhập | Mật khẩu | Ghi chú kiểm thử |
| :--- | :--- | :--- | :--- |
| **Sinh viên (`u1`)** | `2415141122119@sv.ute.udn.vn` | `123456` | Nguyễn Tấn Thắng (130đ), có sẵn bài `p4` đang có 2 yêu cầu chờ duyệt |
| **Sinh viên (`u2`)** | `minhthuk25@sv.ute.udn.vn` | `123456` | Minh Thư (85đ), kiểm thử tách biệt Yêu thích theo tài khoản |
| **Sinh viên (`u3`)** | `trananhk24@sv.ute.udn.vn` | `123456` | Trần Anh (120đ), đã gửi yêu cầu nhận đồ tới bài `p4` |
| **SV bị khóa (`u_locked`)** | `2315053122045@sv.ute.udn.vn` | `123456` | Lê Văn Hoàng (`isLocked = true`), kiểm thử chặn đăng nhập & mở khóa |
| **Quản trị viên (`admin1`)** | `admin@ute.udn.vn` | `admin123` | Phòng CTSV: duyệt bài chờ duyệt (`p_pending_1`), gỡ bài, khóa/mở khóa SV |

---

## 4. Kiểm thử tự động (Unit Test)
Bộ kiểm thử trong `app/src/test/java/com/example/baocaocuoiky/CampusShareMvvmUnitTest.kt` gồm **22 ca JUnit 4** (tổng 23 ca nếu tính cả `ExampleUnitTest`) bao phủ:
- Bộ lọc tìm kiếm 5 tiêu chí (từ khóa không dấu, danh mục, loại tin, độ mới `>= %`, trạng thái không rò rỉ `PENDING`/`HIDDEN`).
- Lưu đủ trường khi sửa bài, bảo vệ trường bất biến (`ownerId`, `postStatus`, `requestCount`, `createdAt`), chặn xóa bài đã hoàn tất (`TAKEN`/`EXCHANGED`).
- Ẩn/hiện bài đăng: giữ nguyên trạng thái `PENDING` khi khôi phục, chặn chủ bài tự mở lại bài bị Admin ẩn (`hiddenBy == "ADMIN"`).
- Tách biệt danh sách Yêu thích theo `userId` và kiểm tra bài tồn tại trước khi lưu yêu thích.
- Phê duyệt yêu cầu trả về `Boolean`, cộng `+20 Điểm Sống Xanh` đúng 1 lần, giới hạn lời nhắn `1..200` ký tự, phân quyền xem liên hệ chỉ cho 2 bên giao dịch `ACCEPTED`.
- Khôi phục phiên chặt chẽ (`SessionRepository.resolveSession`), tạo bài + cộng `+10` điểm nguyên tử chống trùng `postId`, và chặn sinh viên thường gọi thao tác Admin.
