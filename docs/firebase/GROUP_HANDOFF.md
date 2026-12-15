# CampusShare — bàn giao Data/Auth Firebase (Nhóm 10)
Ngày: 15/12/2026

## Các nhánh và trạng thái review
- Firebase audit baseline: `audit/firebase-data-auth-20261215`, commit `3044c1b49e59d26b0f5742b17f3dd5ed26a6cc44`.
- Candidate review PR #6: `codex/campusshare-final-submission-20261215`, HEAD `38acc9fa008dfb6ce1bdb7be43e20e80b627da10`; PR đang Open/Draft và nhắm vào Firebase audit baseline.
- Nhánh tích hợp của nhóm: `merge-baocaocuoiky`, HEAD `ea82c19d4433ad7ef481b498548b70f98aa691c4`.
- Bài cá nhân: `audit/campusshare-ci-20261215`, SQLite local, commit đã kiểm thử `8965eb6fcc6c4a311b76ad9b78af6b6e8cd77b72`.
- Candidate và nhánh tích hợp đã phân kỳ; không merge tự động vào main/develop/merge-baocaocuoiky. Nhóm trưởng phải chốt nhánh nộp chính thức trước khi tích hợp.

## Cấu hình nhóm
Dùng dự án Firebase có sẵn `campusshare-ute`, Android application ID `com.example.baocaocuoiky`.
Không tạo dự án mới. Xác nhận lời mời quyền truy cập Google/Firebase từ nhóm trước khi cấu hình.
Trong Firebase Console, kiểm tra Authentication Email/Password, Firestore, Storage và quota/billing hiện hành. Không thay đổi gói thanh toán nếu chưa có đồng ý của chủ dự án.
Kiểm tra tệp `app/google-services.json` khớp app đăng ký. Không đưa service-account key, mật khẩu hoặc token CI vào Git.
Rules/indexes nằm trong `docs/firebase/`. Chỉ deploy sau khi chủ dự án xác nhận các rules hiện đang chạy và đồng ý thay đổi. Không sử dụng test mode hoặc rules mở công khai.
Từ terminal có quyền trên đúng dự án, lệnh triển khai (chưa được thực hiện):
```sh
firebase deploy --project campusshare-ute --only firestore:rules,firestore:indexes,storage
```

## Build candidate review PR #6
JDK 21, SDK 36.
```powershell
git clone -b codex/campusshare-final-submission-20261215 https://github.com/dpquang-minton27/CampusShare.git
cd CampusShare
.\gradlew.bat -PcampusshareBackend=firebase :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`.
Các tài khoản mẫu local KHÔNG tự trở thành tài khoản Firebase. Tạo tài khoản sinh viên hợp lệ, xác minh email thực; Admin phải do người quản trị cấp quyền trên backend. Không tự cấp quyền Admin từ Android.

## CI đã xác minh trên candidate review

- Commit: `38acc9fa008dfb6ce1bdb7be43e20e80b627da10`.
- GitHub Actions run #16: PASS.
- JUnit: 23/23; 0 failure, 0 error.
- Firestore/Storage Emulator: 4/4 test suite PASS.
- Android: `:app:assembleDebug`, `:app:bundleDebug`, `:app:lintDebug` PASS.
- Lint: 0 lỗi, 647 cảnh báo.
- Source ZIP sạch: 268 file; loại IDE, build output, log, backup, local.properties và private-key/keystore.
- Run: https://github.com/dpquang-minton27/CampusShare/actions/runs/49517456539

## Khác biệt Data/Auth cần nhóm trưởng đối chiếu trước khi tích hợp

Nhánh `merge-baocaocuoiky` có các thay đổi mới chưa nằm trong candidate PR #6:
1. Giữ chỗ MSSV duy nhất bằng collection `studentIds` và kiểm tra email số khớp MSSV.
2. Phục hồi Session từ cache khi Firebase Auth sẵn sàng trước Firestore listener.
3. Giới hạn đọc ContactShare cho các bên tham gia giao dịch thay vì Admin đọc toàn bộ.

Không tự động cherry-pick/merge; xác nhận với nhóm trưởng và ghi nhận đúng tác giả commit.

## Kiểm thử nghiệm thu thật trên 2 thiết bị
Ghi kết quả PASS chỉ khi đã quan sát trực tiếp và lưu bằng chứng; mặc định tất cả NOT RUN.
| ID | Thiết bị A | Thiết bị B | Kỳ vọng |
|---|---|---|---|
| E01 | Đăng ký và xác minh email A | Đăng ký và xác minh email B | Hai UID khác nhau |
| E02 | Đăng nhập A | Đăng nhập B | Hồ sơ chính xác, không lẫn phiên |
| E03 | Đăng bài mới có ảnh | Mở trang chủ | B thấy bài và ảnh mới |
| E04 | Sửa tiêu đề | Quan sát chi tiết bài | B nhận nội dung mới |
| E05 | Mở danh sách yêu cầu | Gửi yêu cầu nhận đồ | A nhận yêu cầu B |
| E06 | Chấp nhận yêu cầu | Mở yêu cầu của tôi | B thấy ACCEPTED, trạng thái bài và liên hệ cập nhật |
| E07 | Thử duyệt lại yêu cầu | Quan sát điểm | Không cộng điểm trùng |
| E08 | Đăng xuất A | B vẫn đăng nhập | Không xóa phiên của B |
| E09 | Đổi avatar A | Đăng nhập A trên thiết bị khác sau khi thoát B | Avatar HTTPS mới từ Firestore |
| E10 | Thử bằng tài khoản không phải Admin | Kiểm tra quyền | Không tự tăng điểm, sửa bài người khác, đọc hồ sơ riêng |
| E11 | Mất mạng, thử đăng bài | Kết nối lại | Không báo thành công nếu ghi/upload chưa xác nhận |
| E12 | Force-stop rồi mở lại | Kiểm tra dữ liệu online | Hồ sơ và bài đăng đã lưu vẫn có |

## Bằng chứng
Lưu ảnh hai máy có cùng ID bài và yêu cầu, ảnh trạng thái trước/sau, log CI, APK đúng commit. Che email, số điện thoại cá nhân và token trong ảnh. CI Firestore/Storage Emulator không tương đương nghiệm thu Firebase Cloud thật.
