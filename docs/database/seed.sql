-- CampusShare Reference Seed Data (khớp với dữ liệu demo trong AppDataStore & Firestore)

INSERT INTO categories (category_id, name, description, is_active) VALUES
    ('books', 'Giáo trình', 'Sách giáo khoa, tài liệu ôn thi, đề cương các khoa', 1),
    ('tech', 'Thiết bị điện tử', 'Máy tính bỏ túi, chuột, tai nghe, cáp sạc', 1),
    ('dorm', 'Đồ dùng KTX', 'Quạt mini, đèn bàn, kệ sách, đồ sinh hoạt', 1),
    ('study', 'Dụng cụ học tập', 'Balo, thước kỹ thuật, bảng vẽ, dụng cụ thực hành', 1);

INSERT INTO users (user_id, full_name, student_id, class_name, email, phone, zalo_phone, green_points, role, is_locked, created_at, updated_at) VALUES
    ('u1', 'Nguyễn Tấn Thắng', '2415141122119', '126LTTD01', '2415141122119@sv.ute.udn.vn', '0796658054', '0796658054', 150, 'STUDENT', 0, 1734000000000, 1734000000000),
    ('u2', 'Lê Minh Tuấn', '2315053122088', '23T2', '2315053122088@sv.ute.udn.vn', '0905111222', '0905111222', 90, 'STUDENT', 0, 1734000000000, 1734000000000),
    ('u3', 'Trần Anh', '2315053122099', '23T1', '2315053122099@sv.ute.udn.vn', '0905333444', '0905333444', 120, 'STUDENT', 0, 1734000000000, 1734000000000),
    ('admin1', 'Quản trị viên UTE', 'ADMIN', 'Phòng CTSV', 'admin@ute.udn.vn', '02363822571', '02363822571', 999, 'ADMIN', 0, 1734000000000, 1734000000000),
    ('u_locked', 'Lê Văn Hoàng', '2315053122045', '23T2', '2315053122045@sv.ute.udn.vn', '0905999888', '0905999888', 10, 'STUDENT', 1, 1734000000000, 1734000000000);
