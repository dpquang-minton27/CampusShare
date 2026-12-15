# CampusShare — Ứng dụng trao đổi và cho tặng đồ dùng sinh viên

Ứng dụng Android Native (Kotlin + XML + View Binding) thuộc đồ án cuối kỳ học phần Lập trình trên Thiết bị Di động (126LTTD01), Khoa Công nghệ Số, Trường Đại học Sư phạm Kỹ thuật – Đại học Đà Nẵng.

- Nhóm thực hiện: Nhóm 10.
- Data/Auth, lưu trữ Local, Session, Profile và Admin: Dương Phước Quang.
- Kiến trúc: MVVM + Repository Pattern.
- Công nghệ: Kotlin, XML, View Binding, Material Design 3, AndroidX Lifecycle, Glide.
- minSdk 24, compileSdk 36, targetSdk 36; JDK 21.

## 1. Chế độ Local-only

Bản audit này không sử dụng Firebase Authentication, Cloud Firestore hoặc Firebase Storage. Đăng nhập, đăng ký, hồ sơ, bài đăng, yêu cầu, yêu thích, điểm Sống Xanh và quyền Admin hoạt động từ dữ liệu cục bộ, không cần kết nối mạng.

AppDataStore lưu snapshot vào SQLite riêng của ứng dụng (SQLiteOpenHelper):
- Hồ sơ, vai trò, trạng thái khóa và điểm thưởng.
- Mật khẩu PBKDF2-HMAC-SHA1 với salt ngẫu nhiên.
- Bài đăng, yêu cầu trao đổi, danh mục và yêu thích.
- Bản sao lưu snapshot trước đó để phục hồi khi payload hiện tại không đọc được.

Ảnh người dùng chọn được sao chép bất đồng bộ vào `filesDir/media/` trước khi ghi URI vào SQLite. Nếu sao chép thất bại, thao tác lưu bị từ chối thay vì lưu URI tạm thời.

## 2. Cách chạy

1. Clone nhánh audit:
   ```bash
   git clone -b audit/campusshare-ci-20261215 https://github.com/dpquang-minton27/CampusShare.git
   ```
2. Mở thư mục chứa `settings.gradle.kts` trong Android Studio.
3. Chọn JDK 21 và cài Android SDK Platform 36.
4. Sync Gradle, chọn emulator/thiết bị Android và chạy cấu hình `app`.

Không cần `google-services.json`, Firebase Console, API key hoặc tài khoản cloud.

## 3. Tài khoản demo

| Vai trò | Email | Mật khẩu |
|---|---|---|
| Sinh viên u1 | `2415141122119@sv.ute.udn.vn` | `123456` |
| Sinh viên u2 | `minhthuk25@sv.ute.udn.vn` | `123456` |
| Sinh viên u3 | `trananhk24@sv.ute.udn.vn` | `123456` |
| Sinh viên bị khóa | `2315053122045@sv.ute.udn.vn` | `123456` |
| Admin | `admin@ute.udn.vn` | `admin123` |

Đây là tài khoản demo local trong source. Lần chạy đầu tiên ứng dụng tạo dữ liệu mẫu và ghi vào bộ nhớ riêng; các thay đổi sau đó được giữ lại sau khi đóng/mở app hoặc khởi động lại thiết bị.

## 4. Build và kiểm thử

Windows PowerShell:
```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest # cần emulator/thiết bị đang chạy
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:bundleDebug
```

Đầu ra:
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- AAB: `app/build/outputs/bundle/debug/app-debug.aab`
- Unit Test: `app/build/reports/tests/testDebugUnitTest/`
- Instrumentation Test: `app/build/reports/androidTests/connected/debug/`
- Lint: `app/build/reports/lint-results-debug.html`

GitHub Actions trên nhánh audit chạy build APK/AAB, Unit Test, SQLite instrumentation test trên Android Emulator và Lint. Chỉ ghi PASS khi workflow của đúng commit phát hành hoàn tất thành công.

## 5. Kiểm thử thủ công

1. Đăng nhập đúng/sai mật khẩu; tài khoản bị khóa không được vào.
2. Đăng ký tài khoản; chặn email/MSSV trùng; đăng xuất và đăng nhập lại.
3. Force-stop và xác nhận phiên được khôi phục.
4. Sửa hồ sơ, chọn avatar, khởi động lại và kiểm tra ảnh còn hiển thị.
5. Tạo/sửa/ẩn/khôi phục/xóa bài; điểm +10 không cộng trùng.
6. Gửi/hủy/từ chối/chấp nhận yêu cầu; chỉ một yêu cầu được chấp nhận; điểm +20 chỉ cộng một lần.
7. Yêu thích được tách biệt theo tài khoản.
8. Admin duyệt bài, ẩn/hiện bài, xóa bài và khóa/mở khóa sinh viên.
9. Bật chế độ máy bay và chạy lại các luồng Local chính.
10. Khởi động lại thiết bị và xác nhận dữ liệu vẫn còn.

## 6. Giới hạn

- Không đồng bộ giữa nhiều thiết bị.
- Không có Firebase Authentication, Firestore hoặc Cloud Storage. Mã OTP đặt lại mật khẩu hiện được mô phỏng cục bộ và hiển thị trong Toast để kiểm thử; không gửi email thật.
- Ảnh URL HTTPS từ dữ liệu mẫu có thể không tải khi ngoại tuyến; ảnh người dùng mới chọn được lưu cục bộ.
- SQLite snapshot phù hợp quy mô đồ án/demo offline, không thay thế Room/backend hoặc CSDL production nhiều người dùng. SharedPreferences chỉ giữ phiên đăng nhập và một số ghi đè hồ sơ nhỏ.
- Mật khẩu được băm, nhưng dữ liệu hồ sơ khác vẫn nằm trong sandbox riêng của ứng dụng; đây không phải mã hóa toàn bộ CSDL.
- Gỡ cài đặt hoặc xóa dữ liệu ứng dụng sẽ xóa dữ liệu Local.

## 7. Checklist trước khi nộp

- [ ] Chốt nhánh/commit phát hành với nhóm.
- [ ] Gradle Sync thành công với JDK 21 và SDK 36.
- [ ] assembleDebug, testDebugUnitTest, connectedDebugAndroidTest, lintDebug và bundleDebug đều thành công.
- [ ] Cài APK và kiểm tra 10 luồng thủ công ở mục 5.
- [ ] Lưu log và APK/AAB từ đúng commit.
- [ ] Cập nhật báo cáo theo kết quả mới; không dùng số PASS cũ nếu chưa chạy lại.
- [ ] ZIP source không chứa local.properties, .gradle, build, keystore hoặc secrets.
