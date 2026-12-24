# Hồ sơ phát triển và đóng góp CampusShare — Nhóm 10

Hồ sơ được đối chiếu ngày 24/12/2026 nhằm bảo toàn quá trình phát triển và phân biệt mã tích hợp cuối kỳ với các mốc thử nghiệm. Không dùng số commit thay cho tỷ lệ đóng góp thực tế của thành viên.

## Mã nguồn cuối kỳ và phạm vi hợp nhất

- Bản tích hợp chính thức trước khi bổ sung hồ sơ: [38b7b28](https://github.com/dpquang-minton27/CampusShare/commit/38b7b28fa2cb21df0ddd5fcfbc7dfb407fea0f22) (PR #7, 22/12/2026).
- Nhánh `develop` kết thúc tại [9275b2b](https://github.com/dpquang-minton27/CampusShare/commit/9275b2baac49bfac26c221f63286d46979a01134), ngày 10/11/2026. Hợp nhất lịch sử gốc của nhánh này và lưu 10 tài liệu bàn giao BC2–BC3 vào thư mục lịch sử. Chín tài liệu BC2–BC3 giữ nguyên nội dung nguồn; bản sao Auth handoff BC2 lược bỏ thông tin đăng nhập mẫu. Các commit gốc không bị sửa.
- Giải quyết khác biệt mã: giữ nguyên toàn bộ mã ứng dụng, tài nguyên giao diện, Gradle, Firebase Rules, cấu hình, script và bộ kiểm thử của bản tích hợp `main`. Phiên bản `com.campusshare.app` cũ không được chép đè lên ứng dụng tích hợp `com.example.baocaocuoiky`.
- Chỉ bổ sung tài liệu và sửa README (bao gồm bỏ thông tin đăng nhập mẫu); không build lại APK/AAB hoặc deploy Firebase Rules. Các kết quả kiểm thử trong hồ sơ là của commit/mốc được ghi rõ, không phải xác nhận chạy lại bản cuối kỳ.
- Hai tài liệu kế hoạch nghiệm thu từ bản audit được lưu dưới dạng minh chứng tham khảo; không hợp nhất toàn bộ lịch sử audit/Codex. Các tag vẫn giữ nguyên commit gốc.

## 1. Lịch sử phát triển BC1–BC3 đã xác minh

| Commit gốc | Tác giả Git | Nội dung |
|---|---|---|
| [fef0316](https://github.com/dpquang-minton27/CampusShare/commit/fef0316c685ffc17a09dfc241e5e0ce00f6db06a) | dpquang-minton27 | Khởi tạo Android Kotlin/XML (đã nằm trong main trước lần hợp nhất này) |
| [bae41c3](https://github.com/dpquang-minton27/CampusShare/commit/bae41c3aa349e305b5f6f3c87ddd8d15c6c30b53) | dpquang-minton27 | Quy trình làm việc hai nhánh |
| [06b9e13](https://github.com/dpquang-minton27/CampusShare/commit/06b9e132b2f9d565c2fda50c4110698d919a7749) | dpquang-minton27 | Auth/Profile và phiên mock BC2 |
| [462fd5a](https://github.com/dpquang-minton27/CampusShare/commit/462fd5adfb98e3592e6357b3e24e068fe151dad4) | dpquang-minton27 | Model dùng chung và Fake Repository |
| [523f127](https://github.com/dpquang-minton27/CampusShare/commit/523f127d87be8b09dc6a015439853f4681efd99e) | dpquang-minton27 | ViewBinding ở các Activity của phiên bản BC2 |
| [9275b2b](https://github.com/dpquang-minton27/CampusShare/commit/9275b2baac49bfac26c221f63286d46979a01134) | dpquang-minton27 | Data Contract v2, Mock/Firebase repositories, xác thực, transaction và tài liệu BC3 |

Những commit trên chứng minh các mốc phát triển gốc, không đồng nghĩa với việc toàn bộ lớp cũ là implementation hiện hành.

## 2. Tài liệu bàn giao gốc

Các tài liệu sau được sao lưu từ `develop` tại 9275b2b. Ngoại trừ thông tin đăng nhập mẫu đã lược bỏ trong BC2 Auth handoff, nội dung được giữ nguyên. Cấu hình, lệnh build và đường dẫn mã trong tài liệu thuộc phiên bản lịch sử; sử dụng [README hiện hành](../../README.md) để chạy bản cuối kỳ. Các liên kết tương đối cũ có thể trỏ đến cấu trúc trong [snapshot develop](https://github.com/dpquang-minton27/CampusShare/tree/9275b2baac49bfac26c221f63286d46979a01134).

- [BC2 — Auth/Profile/session handoff](bc2-bc3/BC2-auth-handoff.md)
- [BC2 — Kết quả kiểm tra](bc2-bc3/BC2-auth-validation.md)
- [BC3 — Hướng dẫn bắt đầu](bc2-bc3/QUANG-BC3-START-HERE.md)
- [BC3 — Data Contract v2](bc2-bc3/BC3-DATA-CONTRACT-V2.md)
- [BC3 — Danh mục file](bc2-bc3/BC3-FILE-INDEX.md)
- [BC3 — Cấu hình Firebase](bc2-bc3/BC3-FIREBASE-SETUP.md)
- [BC3 — Bàn giao cho Trọng và Thắng](bc2-bc3/BC3-HANDOFF-TO-TRONG-THANG.md)
- [BC3 — Ownership và Git](bc2-bc3/BC3-OWNERSHIP-DEVELOP.md)
- [BC3 — Bảo mật và trạng thái giao dịch](bc2-bc3/BC3-SECURITY-AND-STATE.md)
- [BC3 — Kế hoạch kiểm thử](bc2-bc3/BC3-TESTPLAN.md)

## 3. Đối chiếu với bản tích hợp cuối kỳ

| Phạm vi | Bản BC2–BC3 / audit | Bản main giữ lại |
|---|---|---|
| Data, Auth/Profile | Repository mock/Firebase và UI cũ, Data Contract v2 | `app/src/main/java/com/example/baocaocuoiky/data/` và `ui/auth/`, `ui/profile/` |
| Session, quyền, Admin | Phiên và quyền theo hợp đồng BC3; audit có bản vá profile/UID | `SessionRepository`, `UserRepository`, `FirestoreAdminService`, `docs/firebase/firestore.rules`; không thay thế cơ chế fallback hiện hành |
| Request, liên hệ | Transaction và cơ chế chọn yêu cầu thắng BC3; audit kiểm thử quyền | `RequestRepository`, `FirestoreCommandService`, ContactShare giới hạn người liên quan |
| Bảo mật tài khoản | BC3/audit cũ | Bảo toàn kiểm tra `studentIds`, đối chiếu MSSV với email số và kiểm soát tài khoản hiện hành |
| Kiểm thử và build | Mốc BC2/BC3, nhánh SQLite thử nghiệm, candidate Firebase | Giữ nguyên SDK, Gradle, Firebase Rules và bộ test của bản cuối kỳ; không áp kết quả CI mốc khác cho main |

Mã các thành viên trên bản tích hợp giữ nguyên. Phân công nhóm: Nguyễn Tấn Thắng (chi tiết, yêu thích, yêu cầu, kiểm thử & điều phối); Nguyễn Vương Trọng (Home, Search, Post); Dương Phước Quang (Data, Auth, Profile, Session, Admin). Những thay đổi tích hợp chéo cần ghi nhận đúng theo lịch sử commit, không chuyển tác giả.

## 4. Kết quả rà soát thử nghiệm ngày 15/12/2026

Các tag lưu trữ không phải nhánh phát hành:
- [archive/audit-campusshare-ci-20261215](https://github.com/dpquang-minton27/CampusShare/tree/archive/audit-campusshare-ci-20261215) — 8965eb6, hướng SQLite local, khác kiến trúc cuối kỳ.
- [archive/audit-firebase-data-auth-20261215](https://github.com/dpquang-minton27/CampusShare/tree/archive/audit-firebase-data-auth-20261215) — 3044c1b, mốc rà soát Firebase.
- [archive/codex-campusshare-final-submission-20261215](https://github.com/dpquang-minton27/CampusShare/tree/archive/codex-campusshare-final-submission-20261215) — d1c42a8, candidate có hỗ trợ Codex; PR #6 đã đóng mà không merge.

Hai tài liệu kế hoạch từ candidate được lưu nguyên văn, chỉ làm tham khảo:
- [Ma trận nghiệm thu Firebase Cloud](audit-2026-12-15/MANUAL_TEST_MATRIX.md)
- [Kịch bản video demo](audit-2026-12-15/VIDEO_SHOT_LIST.md)

CI candidate tại [38acc9f, run #16](https://github.com/dpquang-minton27/CampusShare/actions/runs/49517456539) ghi nhận JUnit 23/23, Firestore/Storage Emulator 4/4 suite và Android assembleDebug/bundleDebug/lintDebug thành công. Đây không phải báo cáo kiểm thử lại `main`. Firebase Cloud trên thiết bị thực và các ca nghiệm thu còn cần bằng chứng riêng.

## 5. Nguyên tắc ghi nhận Git

Bảo toàn SHA, tác giả và thời gian gốc của các commit phát triển. Không tạo lại commit cũ, không thay đổi tác giả của thành viên khác, không backdate hoặc thêm commit chỉ nhằm tăng số lượng. Thống kê Contributors không bao quát công việc ngoài nhánh mặc định, Trello, tài liệu hoặc kiểm thử thủ công; cũng không phải thước đo tỷ lệ đóng góp.
