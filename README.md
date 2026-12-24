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
  `UI (Activity / Fragment / Adapter) → ViewModel (LiveData) → Repository → Local / Firebase Data Source`
- **Giao diện:** Material Design 3, XML Layout, **View Binding 100%** (không sử dụng `findViewById`), Glide 4.16.0.
- **Lưu trữ dữ liệu & Đồng bộ nhiều thiết bị (Phương án B):** Tích hợp **Firebase Authentication + Cloud Firestore (bật Offline Persistence + Realtime Sync) + Firebase Storage** (`data/remote/`), đồng thời hỗ trợ chế độ demo Local (`AppDataStore` + `SharedPreferences`) **chỉ khi chọn tường minh** `-PcampusshareBackend=local`; build Firebase mặc định yêu cầu `app/google-services.json`. Kèm bộ Security Rules (`docs/firebase/firestore.rules`, `docs/firebase/storage.rules`, `docs/firebase/FIREBASE_SETUP.md`) và lược đồ SQL tham chiếu (`docs/database/schema.sql`, `docs/database/seed.sql`).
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
- **Android SDK Platform 37** và máy ảo Emulator API 26 trở lên (khuyến nghị API 35/36) hoặc điện thoại Android thật.

### Các bước chạy trên Android Studio
1. Giải nén thư mục mã nguồn (hoặc `git clone -b main https://github.com/dpquang-minton27/CampusShare.git`).
2. Mở Android Studio → chọn **File → Open** → chọn thư mục dự án chứa tệp `settings.gradle.kts`.
3. Mặc định Gradle chọn Firebase: chép tệp `google-services.json` từ Firebase Console vào `app/google-services.json`. Muốn chạy không có Firebase, chọn `-PcampusshareBackend=local` cho bản Debug theo `docs/firebase/FIREBASE_SETUP.md`.
4. Chờ **Gradle Sync** hoàn tất, chọn máy ảo Emulator (hoặc thiết bị Android qua USB Debugging) và nhấn **Run ▶**.

### Các lệnh Gradle (Windows PowerShell)
```powershell
# Build Firebase (cần app/google-services.json và Rules đã triển khai)
.\gradlew.bat :app:assembleDebug -PcampusshareBackend=firebase

# Build và chạy bộ unit test dùng dữ liệu mẫu Local (không cần google-services.json)
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest -PcampusshareBackend=local

# Kiểm thử Firestore Rules riêng trên Emulator (cần Firebase CLI và Node.js)
npm --prefix rules-tests install
firebase emulators:exec --project demo-campusshare-p0-test --only firestore "npm --prefix rules-tests test"

# Đóng gói tệp Android App Bundle (.aab) bản Debug
.\gradlew.bat :app:bundleDebug
```
- APK đầu ra: `app/build/outputs/apk/debug/app-debug.apk`
- AAB đầu ra: `app/build/outputs/bundle/debug/app-debug.aab` (để xuất bản Release có ký số, dùng **Build → Generate Signed App Bundle / APK...** trong Android Studio).

---

## 3. Tài khoản Demo tích hợp sẵn (Student & Admin)

Chỉ sử dụng dữ liệu mẫu khi build **Local Debug**. Tài khoản thử nghiệm được định nghĩa trong fixture của `AppDataStore`; không công khai thông tin đăng nhập trong README. Firebase Authentication yêu cầu tài khoản riêng đã xác minh email và quyền Admin do người quản trị cấp, không dùng thông tin demo cho Firebase thật.

| Vai trò mẫu | Mục đích kiểm thử |
| :--- | :--- |
| Sinh viên (`u1`) | Bài đăng và yêu cầu chờ duyệt |
| Sinh viên (`u2`) | Kiểm thử tách biệt Yêu thích theo tài khoản |
| Sinh viên (`u3`) | Kiểm thử gửi yêu cầu nhận đồ |
| Sinh viên bị khóa (`u_locked`) | Kiểm thử chặn đăng nhập và mở khóa |
| Quản trị viên (`admin1`) | Duyệt, gỡ bài và khóa/mở khóa tài khoản |

---

## 4. Kiểm thử tự động (Unit Test)
Bộ kiểm thử trong `app/src/test/java/com/example/baocaocuoiky/CampusShareMvvmUnitTest.kt` gồm **24 ca JUnit 4** (tổng 25 ca nếu tính cả `ExampleUnitTest`) dùng dữ liệu mẫu **Local**, chạy với `-PcampusshareBackend=local`. Khi chọn Firebase, 24 ca Local được đánh dấu **skipped** bằng JUnit assumption; đây không phải kết quả xác nhận Firebase hoạt động đúng. Kiểm thử Firestore Rules chạy riêng bằng Emulator theo lệnh ở trên. Bộ Local bao phủ:
- Bộ lọc tìm kiếm 5 tiêu chí (từ khóa không dấu, danh mục, loại tin, độ mới `>= %`, trạng thái không rò rỉ `PENDING`/`HIDDEN`).
- Lưu đủ trường khi sửa bài, bảo vệ trường bất biến (`ownerId`, `postStatus`, `requestCount`, `createdAt`), chặn xóa bài đã hoàn tất (`TAKEN`/`EXCHANGED`).
- Ẩn/hiện bài đăng: giữ nguyên trạng thái `PENDING` khi khôi phục, chặn chủ bài tự mở lại bài bị Admin ẩn (`hiddenBy == "ADMIN"`).
- Tách biệt danh sách Yêu thích theo `userId` và kiểm tra bài tồn tại trước khi lưu yêu thích.
- Phê duyệt yêu cầu trả về `Boolean`, cộng `+20 Điểm Sống Xanh` đúng 1 lần, giới hạn lời nhắn `1..200` ký tự, phân quyền xem liên hệ chỉ cho 2 bên giao dịch `ACCEPTED`.
- Khôi phục phiên chặt chẽ (`SessionRepository.resolveSession`), tạo bài + cộng `+10` điểm nguyên tử chống trùng `postId`, và chặn sinh viên thường gọi thao tác Admin.

---

## 5. Quản lý Git và minh chứng đóng góp

- **`main`**: mã nguồn tích hợp cuối kỳ, dùng để clone, build và chấm bài. Bản ứng dụng trước khi hợp nhất hồ sơ phát triển: commit [`38b7b28`](https://github.com/dpquang-minton27/CampusShare/commit/38b7b28fa2cb21df0ddd5fcfbc7dfb407fea0f22) (PR #7).
- **`develop`**: lịch sử phát triển BC1–BC3; giữ nguyên commit [`9275b2b`](https://github.com/dpquang-minton27/CampusShare/commit/9275b2baac49bfac26c221f63286d46979a01134). Mã ở mốc này thuộc cấu trúc Android cũ, không phải bản build cuối kỳ.
- [Minh chứng kỹ thuật và lịch sử đóng góp](docs/history/README.md): tài liệu bàn giao BC2/BC3 gốc được tích hợp cùng lịch sử commit của `develop`. Mã ứng dụng, cấu hình build, Firebase Rules và bộ test hiện hành trên `main` giữ nguyên.
- Các nhánh thử nghiệm audit/Codex đã lưu bằng [Git Tag](https://github.com/dpquang-minton27/CampusShare/tags). Không merge nguyên bản thử nghiệm vào bản nộp; các kết quả CI của snapshot khác không được coi là kiểm thử lại bản cuối kỳ.
- [GitHub Contributors](https://github.com/dpquang-minton27/CampusShare/graphs/contributors) thống kê các commit không phải merge trên `main`, không phải tỷ lệ đóng góp cá nhân. Phân công được đối chiếu theo báo cáo nhóm, commit, tài liệu bàn giao và Trello.
