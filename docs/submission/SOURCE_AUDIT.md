# Đối chiếu Git và source trước khi bàn giao

Ngày 15/12/2026. Điểm xuất phát sạch `3044c1b49e59d26b0f5742b17f3dd5ed26a6cc44`. Các tham chiếu dưới đây lấy từ origin, trước khi sửa. Cột lệch là số commit riêng của nhánh so với số commit riêng của điểm xuất phát.

| Nhánh | HEAD | applicationId | Tính năng và lịch sử | Lệch |
|---|---|---|---|---|
| `main` | `fdbfd4b1f4b001576aa043062215791e4dd40c30` | `com.example.baocaocuoiky` | App nhóm tích hợp các màn hình nghiệp vụ; PR #3 được merge ở `df0fab1`, sau đó cập nhật README. Snapshot này đứng trước rules Firebase trong nhánh audit. | 0 / 21 |
| `develop` | `9275b2baac49bfac26c221f63286d46979a01134` | `com.campusshare.app` | Nhánh scaffold, mock Auth/Profile, Data Contract v2, repository mock/Firebase và giao dịch request BC3. Luồng UI khác bản tích hợp. | 5 / 40 |
| `merge-baocaocuoiky` | `ea82c19d4433ad7ef481b498548b70f98aa691c4` | `com.example.baocaocuoiky` | Bản tích hợp có Firebase; commit mới bổ sung MSSV duy nhất/numeric email, Session cache fallback, ContactShare privacy và cải tiến nghiệp vụ. | 8 / 4 |
| `codex/campusshare-final-submission-20261215` | `38acc9fa008dfb6ce1bdb7be43e20e80b627da10` | `com.example.baocaocuoiky` | Candidate PR #6: Firebase Auth/Firestore/Storage, Firestore + Storage Emulator, CI APK/AAB, Lint và source ZIP sạch. | 10 / 0 |
| `audit/firebase-data-auth-20261215` | `3044c1b49e59d26b0f5742b17f3dd5ed26a6cc44` | `com.example.baocaocuoiky` | Bản đánh giá đồng bộ qua Internet dùng Auth, Firestore, Storage; có bản vá avatar và CI Android/Firestore cô lập. | 0 / 0 |
| `audit/campusshare-ci-20261215` | `8965eb6fcc6c4a311b76ad9b78af6b6e8cd77b72` | `com.example.baocaocuoiky` | Hướng SQLite cục bộ; commit riêng về lưu bền, hash mật khẩu, sao chép ảnh và kiểm thử Android. | 15 / 12 |

PR #6 nhắm vào `audit/firebase-data-auth-20261215`, không nhắm vào `merge-baocaocuoiky`. So sánh audit→candidate: 10 ahead/0 behind; audit→merge: 8 ahead/4 behind; candidate và merge có lần lượt 14 và 8 commit riêng. PR đang Open/Draft, mergeable với base audit nhưng chưa được Merge. Nhóm trưởng phải xác nhận nhánh nộp chính thức và chọn cách tích hợp; không merge máy móc.

## Kiểm tra source

| Phạm vi | Kết quả rà soát |
|---|---|
| Auth, Email, Reset | Dùng Firebase UID cho hồ sơ, bắt buộc email xác minh trước nghiệp vụ, Firebase reset qua email. Đã bổ sung gửi lại email khi đăng nhập bằng đúng thông tin nhưng chưa xác minh. |
| Session, Profile | Candidate kiểm tra UID/email khi phục hồi; chưa có fallback đồng bộ nếu cache chưa nạp. Nhánh merge mới bổ sung Session cache fallback. Avatar Firebase dùng HTTPS từ Firestore. |
| Categories, Admin | Danh mục mặc định hiển thị nếu remote trống; seed chỉ với Admin. Rules giới hạn Admin client vào duyệt/gỡ bài và khóa/mở sinh viên. |
| Post, Search, Detail | Home/Search đọc snapshot hợp nhất bài công khai và bài của chính mình, lọc nghiệp vụ ở ViewModel; kiểm tra quyền sở hữu và trạng thái khi ghi. Bổ sung validation cho trường bài công khai và URL ảnh Firebase. |
| Favorite, Request | Yêu thích tách theo UID; giao dịch giữ bộ đếm/trạng thái và reward event. Candidate hiện cho Admin đọc ContactShare; nhánh merge mới giới hạn cho người tham gia. Cần chốt chính sách quyền riêng tư. |
| Storage | Upload giới hạn UID, MIME, kích thước; Firebase chỉ lưu URL sau khi upload thành công. Firestore/Storage Emulator 4/4 suite PASS; Firebase Cloud thật vẫn NOT RUN. |

**NEEDS USER ACTION** · Các DOCX báo cáo đã có trong Library nhưng chưa được đưa vào `submission-input/` của gói bàn giao; cần xác nhận bản cuối và ảnh Trello thật. Kiểm thử Outlook, Firebase Cloud hai thiết bị, Admin device, Storage Cloud và E2E vẫn NOT RUN.

## CI candidate — 15/12/2026

- Commit: `38acc9fa008dfb6ce1bdb7be43e20e80b627da10`; GitHub Actions run #16 PASS.
- JUnit 23/23; Firestore/Storage Emulator 4/4 suite.
- Android assembleDebug, bundleDebug, lintDebug PASS; 0 lỗi, 647 cảnh báo.
- Source ZIP 268 file; loại IDE, build, log, backup, local.properties và private-key/keystore.
- Không deploy Firebase Rules production.

## Khác biệt cần đối chiếu

Candidate PR #6 chưa có studentId reservation/numeric email match, Session cache fallback và ContactShare privacy restriction hiện có trên `merge-baocaocuoiky`. Đây là khác biệt Data/Auth, cần review có chọn lọc sau khi nhóm trưởng chốt nhánh nộp. Không nhận commit của thành viên khác là phần đóng góp cá nhân.

## Nguồn xác minh riêng của Quang

- Khởi tạo Android Kotlin/XML do Quang thực hiện. Commit có bằng chứng source, cần đối chiếu thẻ Trello để gắn chính thức với BC1. [fef0316](https://github.com/dpquang-minton27/CampusShare/commit/fef0316c685ffc17a09dfc241e5e0ce00f6db06a)
- BC2 mock Authentication/Profile do Quang thực hiện, có code và test. [06b9e13](https://github.com/dpquang-minton27/CampusShare/commit/06b9e132b2f9d565c2fda50c4110698d919a7749)
- BC3 Data/Auth/Profile và phần giao dịch tầng Data do Quang thực hiện. `git branch -r --contains` chỉ trả `origin/develop` cho commit này. Không chứng minh BC3 nằm trong snapshot app tích hợp. [9275b2b](https://github.com/dpquang-minton27/CampusShare/commit/9275b2baac49bfac26c221f63286d46979a01134)
- Sửa avatar đồng bộ và CI Firebase ở nhánh audit của Quang. [e7c5b8f](https://github.com/dpquang-minton27/CampusShare/commit/e7c5b8f)
- Luồng gửi lại thư trên nhánh tích hợp có commit của Trọng. Bản vá trên nhánh bàn giao dùng hành vi tương ứng và giữ trạng thái chờ đến lúc Firebase trả kết quả. Giao diện Home/Search/Post và Detail/Favorite/Request vẫn ghi công tương ứng cho Trọng và Thắng theo README và lịch sử Git. [71f94ba](https://github.com/dpquang-minton27/CampusShare/commit/71f94baf4e3a3d4bbe41dfd33bf6a05ed1de48c2)
