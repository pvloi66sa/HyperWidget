# Widget Studio (HyperOS)

Widget đồng hồ + thời tiết (Open-Meteo) + lịch âm cho màn hình chính Android / HyperOS,
thiết kế theo tinh thần widget iOS: chữ rõ, khoảng thở rộng, một màu nhấn duy nhất.

| Mẫu | Kích thước | Nội dung |
|---|---|---|
| Tối giản | 4×2 | Giờ lớn, nhiệt độ, ngày dương + âm |
| Chi tiết | 4×2 | Giờ + thời tiết đầy đủ (nơi, C/T), can chi, ngày rằm |
| Lịch âm | 4×2 | Ngày âm cỡ lớn, can chi, nhắc Mùng 1 / Rằm |
| Lịch tháng | 2×2 | Lịch tháng âm dương, chạm ‹ › để đổi tháng, chạm tiêu đề để về hôm nay |
| Dọc | 2×4 | Giờ – thời tiết – ngày âm xếp dọc |
| Dải mini | 4×1 | Một dòng: giờ, ngày, thời tiết |

Giao diện: **Sáng**, **Tối**, **Kính** (nền tối trong suốt, đọc rõ trên mọi hình nền) và 5 màu nhấn
theo bảng màu hệ thống của Apple. Ứng dụng có bản xem trước trực tiếp cho mọi mẫu.

## Lấy file APK bằng GitHub (không cần Android Studio)
1. Đẩy toàn bộ mã lên một repo GitHub (nhớ có thư mục `.github/workflows/build.yml`).
2. Vào tab **Actions** → **Build APK** → **Run workflow** (hoặc tự chạy sau mỗi lần commit).
3. Chờ 3–6 phút, mở lần chạy xong, tải **HyperWidget-apk** ở mục Artifacts, giải nén ra `app-debug.apk`.
4. Chép vào điện thoại và cài (cho phép cài từ nguồn không rõ).

## Cấu trúc mã
- `Style.kt` – bảng màu (Light / Dark / Kính) và màu nhấn.
- `Renderer.kt` – `Snapshot` tính dữ liệu một lần, vẽ cho mọi widget.
- `CalendarWidget.kt` – widget lịch tháng.
- `Weather.kt` – gọi Open-Meteo, theo vị trí gần nhất mà hệ thống có sẵn (không tốn pin).
- `Providers.kt` – WorkManager (30 phút/lần, bỏ qua nếu dữ liệu còn mới), các widget provider.
- `MainActivity.kt` – màn hình cài đặt kiểu iOS Settings.
- `Lunar.kt` – thuật toán âm lịch Hồ Ngọc Đức (UTC+7).
