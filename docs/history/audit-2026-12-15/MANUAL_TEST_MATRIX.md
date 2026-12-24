# Ma trận nghiệm thu Firebase Cloud — Nhóm 10

Hai điện thoại A/B, hai tài khoản sinh viên đã xác minh, cùng APK và SHA-256 trong bộ bàn giao. Lưu thời điểm, phiên bản Android, ID bài/yêu cầu đã che dữ liệu cá nhân và ảnh/log của hai thiết bị trong `submission/evidence/`.

| ID | Thao tác | Kết quả mong đợi | Trạng thái |
|---|---|---|---|
| M01 | A và B đăng ký bằng hai email sinh viên, mở link Outlook | Hai UID riêng; trước xác minh không vào nghiệp vụ; đăng nhập lại có thể gửi lại thư | NOT RUN |
| M02 | A yêu cầu đặt lại mật khẩu, mở link và đăng nhập | Mật khẩu mới dùng được, mật khẩu cũ bị từ chối | NOT RUN |
| M03 | A đăng bài có ảnh, B theo dõi Home và mở Chi tiết | B thấy đúng bài và ảnh, A được cộng điểm một lần | NOT RUN |
| M04 | B tìm kiếm có dấu/không dấu và thử các bộ lọc; A sửa bài | B thấy kết quả đúng và nội dung mới, bài ẩn/chờ duyệt của A không lọt vào feed | NOT RUN |
| M05 | B thêm/bỏ yêu thích; đổi tài khoản trên B | Yêu thích tách theo UID, bản ghi đã lưu còn sau khi mở lại | NOT RUN |
| M06 | B gửi yêu cầu, A mở danh sách nhận và duyệt | Hai máy thấy trạng thái ACCEPTED, bài kết thúc và điểm chỉ cộng một lần | NOT RUN |
| M07 | Thử từ chối, hủy và các yêu cầu cạnh tranh | Chỉ đúng bên được thao tác; một yêu cầu thắng; liên hệ chỉ trong giao dịch đã chấp nhận | NOT RUN |
| M08 | A đổi thông tin và avatar; mở lại hồ sơ trên máy thứ hai | Tải hồ sơ và avatar HTTPS đúng UID | NOT RUN |
| M09 | Dùng Admin được cấp quyền để duyệt bài chờ, gỡ bài, khóa/mở sinh viên | Admin thực hiện được; sinh viên bị chặn; chủ bài không tự khôi phục bài bị Admin ẩn | NOT RUN |
| M10 | B ngắt mạng, thử đăng/sửa có ảnh, bật lại | Không báo thành công khi upload hoặc giao dịch chưa được xác nhận | NOT RUN |
| M11 | Force-stop, mở lại, đăng xuất và đổi từ A sang B | Phục hồi đúng tài khoản hợp lệ và không lẫn phiên | NOT RUN |

**NEEDS USER ACTION** · Quang và nhóm trưởng chuẩn bị hai máy, hai email thật, quyền Admin đã cấp và xác nhận cấu hình Firebase hiện hành. Chỉ đánh PASS khi có bằng chứng quan sát. Firestore/Storage Emulator kiểm tra rules, snapshot và quyền upload/xóa ảnh; bảng trên dành cho luồng thực tế qua Internet.
