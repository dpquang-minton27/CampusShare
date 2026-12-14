# CampusShare — Ứng dụng Trao đổi và Cho tặng Đồ dùng Sinh viên

Ứng dụng di động **Native Android (Kotlin + XML)** thuộc đồ án cuối kỳ học phần **Lập trình trên Thiết bị Di động (126LTTD01)** — Khoa Công nghệ Số, Trường Đại học Sư phạm Kỹ thuật – Đại học Đà Nẵng.

- **Giảng viên hướng dẫn:** ThS. Đỗ Phú Huy
- **Nhóm thực hiện:** Nhóm 10
  - **Nguyễn Tấn Thắng** (Nhóm trưởng) — MSV: `2415141122119` — Chi tiết bài đăng, Yêu thích, Yêu cầu nhận/duyệt đồ, Liên hệ Zalo, Kiểm thử JUnit
  - **Nguyễn Vương Trọng** — MSV: `2415053122143` — Trang chủ, Tìm kiếm & Lọc 5 tiêu chí, Đăng tin, Chỉnh sửa tin, Bài đăng của tôi
  - **Dương Phước Quang** — MSV: `2415053122131` — Tầng Data (`SessionRepository`, `AppDataStore`, `SessionManager`, `ProfileLocalStore`), Xác thực, Hồ sơ cá nhân, Quản trị Admin

---

## 1. Kiến trúc & Công nghệ

- **Nền tảng:** Android (`minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`), Kotlin, Java 11, Gradle Kotlin DSL.
- **Kiến trúc:** **MVVM (Model – View – ViewModel) + Repository Pattern** với luồng dữ liệu một chiều:
  `UI (Activity / Fragment / Adapter) → ViewModel (LiveData) → Repository → Local Data Source`
- **Giao diện:** Material Design 3, XML Layout, **View Binding 100%** (không sử dụng `findViewById`), Glide 4.16.0.
- **Lưu trữ dữ liệu:** Phiên bản học phần sử dụng tầng lưu trữ cục bộ (`AppDataStore` kèm dữ liệu mẫu seed sẵn + `SessionManager` & `ProfileLocalStore` qua `SharedPreferences`), **không yêu cầu cài đặt máy chủ hay import tệp `.sql` riêng**.
- **Gói mã nguồn chính (`com.example.baocaocuoiky`):**
  - `data/model`: `User`, `Post` (`PostType`, `PostStatus`), `ExchangeRequest` (`RequestStatus`)
  - `data/local`: `AppDataStore`, `SessionManager`, `ProfileLocalStore`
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
- **Android SDK Platform 37** và máy ảo Emulator API 26 trở lên (khuyến nghị API 35/36) hoặc điện thoại Android thật.

### Các bước chạy trên Android Studio
1. Giải nén thư mục mã nguồn (hoặc `git clone https://github.com/dpquang-minton27/CampusShare.git`).
2. Mở Android Studio → chọn **File → Open** → chọn thư mục dự án chứa tệp `settings.gradle.kts`.
3. Chờ **Gradle Sync** hoàn tất.
4. Chọn máy ảo Emulator (hoặc thiết bị Android qua USB Debugging) và nhấn **Run ▶**.

### Các lệnh Gradle (Windows PowerShell)
```powershell
# Biên dịch APK Debug và chạy toàn bộ 16 ca kiểm thử đơn vị JUnit 4
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest

# Đóng gói tệp Android App Bundle (.aab) bản Debug
.\gradlew.bat :app:bundleDebug
```
- APK đầu ra: `app/build/outputs/apk/debug/app-debug.apk`
- AAB đầu ra: `app/build/outputs/bundle/debug/app-debug.aab` (để xuất bản Release có ký số, dùng **Build → Generate Signed App Bundle / APK...** trong Android Studio).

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
Bộ kiểm thử trong `app/src/test/java/com/example/baocaocuoiky/CampusShareMvvmUnitTest.kt` gồm **16 ca JUnit 4** bao phủ:
- Bộ lọc tìm kiếm 5 tiêu chí (từ khóa không dấu, danh mục, loại tin, độ mới `>= %`, trạng thái không rò rỉ `PENDING`/`HIDDEN`).
- Lưu đủ trường khi sửa bài, chuẩn hóa danh mục `personal → study`, kiểm tra quyền sở hữu.
- Tách biệt danh sách Yêu thích theo `userId`.
- Phê duyệt yêu cầu trả về `Boolean`, cộng `+20 Điểm Sống Xanh` đúng 1 lần, chặn duyệt trùng và chặn `actingUserId` rỗng.
- Khôi phục phiên chặt chẽ (`SessionRepository.resolveSession`) và tạo bài + cộng `+10` điểm nguyên tử (`createPostAndAwardPoints`).
