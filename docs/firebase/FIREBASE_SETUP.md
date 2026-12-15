# Firebase setup — CampusShare Nhóm 10

## Project hiện có
- Firebase project ID: `campusshare-ute`
- Android application ID: `com.example.baocaocuoiky`
- Cloud Storage bucket: `campusshare-ute.firebasestorage.app`
- Android config: `app/google-services.json` (đã có trong nhánh Firebase hiện tại).
- Không tạo Firebase project mới và không thay project ID nếu chưa được nhóm trưởng đồng ý.

## Việc cần kiểm tra trong Firebase Console
Mở [Firebase Console](https://console.firebase.google.com/project/campusshare-ute/overview), chọn đúng project `campusshare-ute`.

1. **Authentication → Sign-in method**: bật Email/Password.
2. **Authentication → Users**: sau khi sinh viên đăng ký, xác nhận tài khoản đã xuất hiện và emailVerified chuyển thành true sau khi bấm link Outlook.
3. **Firestore Database**: xác nhận database mặc định đã được tạo; kiểm tra Rules và Indexes theo `firebase.json`.
4. **Storage**: xác nhận bucket đúng như trên và Rules giới hạn đường dẫn theo UID.
5. **Project settings → Your apps**: Android package phải đúng `com.example.baocaocuoiky`.

Nếu không có quyền truy cập Console, nhờ nhóm trưởng cấp quyền phù hợp. Không dùng tài khoản hoặc mật khẩu Google/Firebase của người khác. Không gửi service-account JSON, private key, token hay mật khẩu vào Git/Zalo.

## Quy trình sinh viên đăng ký
1. Mở app → Đăng ký.
2. Nhập họ tên, MSSV, email `@sv.ute.udn.vn`, số điện thoại, mật khẩu từ 6 ký tự và xác nhận.
3. Mở Outlook bằng tài khoản email sinh viên; kiểm tra Inbox, Junk/Spam và Other.
4. Mở email Firebase và bấm Verify email.
5. Quay lại app, đăng nhập bằng email sinh viên và mật khẩu đã tạo trong CampusShare.
6. Nếu email đã tồn tại, không đăng ký lặp; quay lại đăng nhập hoặc dùng chức năng quên mật khẩu.

Mật khẩu CampusShare không phải mật khẩu Outlook. Không gửi mật khẩu thật trong ảnh minh chứng.

## Build đúng backend
Backend mặc định của nhánh Firebase là Firebase. Lệnh Windows:
```powershell
.\gradlew.bat -PcampusshareBackend=local :app:testDebugUnitTest
.\gradlew.bat -PcampusshareBackend=firebase :app:assembleDebug :app:lintDebug :app:bundleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`
AAB: `app/build/outputs/bundle/debug/app-debug.aab`

Chỉ dùng `-PcampusshareBackend=local` để chạy bộ unit test local độc lập; không dùng APK local để chứng minh đồng bộ Internet.

## Kiểm thử hai thiết bị
- A đăng nhập tài khoản Quang, đăng một bài có ảnh.
- B đăng nhập tài khoản sinh viên khác trên điện thoại khác và xác nhận bài A xuất hiện.
- B gửi yêu cầu nhận bài; A xác nhận nhận được yêu cầu và chấp nhận.
- B xác nhận trạng thái ACCEPTED và nội dung liên hệ chỉ hiện sau khi yêu cầu được chấp nhận.
- Thử đăng xuất/đăng nhập lại; kiểm tra bài đăng vẫn tồn tại trên Firestore.
- Ghi lại ảnh/video và mã commit APK đang chạy.

## Kiểm thử Rules trên Emulator cô lập

Chạy cả Firestore Emulator và Storage Emulator bằng project demo, không dùng dữ liệu production:

```powershell
npm --prefix rules-tests ci --no-audit --no-fund
npx --yes firebase-tools@14 emulators:exec --project demo-campusshare-p0-test --only firestore,storage "npm --prefix rules-tests test"
```

Bộ test kiểm tra quyền truy cập Firestore, đồng bộ snapshot và Storage Rules (UID sở hữu, email xác minh, tài khoản bị khóa, MIME, dung lượng và xóa tệp). Kết quả Emulator không thay thế kiểm thử Firebase Cloud trên thiết bị thật.

## Rules deployment
Rules trong repository phải được kiểm tra bằng Firebase Emulator trước khi triển khai. Lệnh deploy sẽ ghi đè rules hiện tại của project bằng nội dung trong repository; chỉ nhóm trưởng/chủ project có quyền mới nên thực hiện sau khi đối chiếu bản đang chạy:
```powershell
firebase deploy --project campusshare-ute --only firestore:rules,firestore:indexes,storage
```
Không bật test mode hoặc rules mở công khai.
