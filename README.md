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

Giao diện: **Tự động** (đổi sáng/tối theo máy), **Sáng**, **Tối**, **Kính** (nền tối trong suốt, đọc rõ
trên mọi hình nền) và 5 màu nhấn theo bảng màu hệ thống của Apple. Icon thời tiết dạng vector, tô theo màu chữ.

Kéo giãn widget là bố cục tự đổi: thu về 2×2 thành bản gọn, kéo 4×2 xuống 4×1 thành dải một dòng,
lịch tháng kéo to thì chữ to theo. Trong app có bản xem trước trực tiếp và nút **＋ Thêm** để đưa widget
ra màn hình chính.

Có thêm: chất lượng không khí (AQI), ngày lễ Việt Nam (tô màu trên lịch tháng, nhắc trước 7 ngày),
tìm bất kỳ thành phố nào trên thế giới, chạm vào thời tiết để mở app Thời tiết của Xiaomi.

## Lấy file APK bằng GitHub (không cần Android Studio)
1. Đẩy toàn bộ mã lên một repo GitHub (nhớ có thư mục `.github/workflows/build.yml`).
2. Vào tab **Actions** → **Build APK** → **Run workflow** (hoặc tự chạy sau mỗi lần commit).
3. Chờ 3–6 phút, mở lần chạy xong, tải **HyperWidget-apk** ở mục Artifacts, giải nén ra `app-release.apk`.
4. Chép vào điện thoại và cài (cho phép cài từ nguồn không rõ).
5. Mở app, trong mục **Chạy ổn định trên HyperOS** bật *Tự khởi động* và *Pin không hạn chế*.

## Khóa ký cố định (để cập nhật mà không mất widget)
Android chỉ cho cài đè bản mới khi APK được ký **cùng một khóa**. Repo này công khai nên khóa
không nằm trong mã nguồn mà nằm trong GitHub Secrets:

1. Vào repo → **Settings → Secrets and variables → Actions → New repository secret**.
2. Tạo `KEYSTORE_B64`: dán nội dung tệp `KEYSTORE_B64.txt`.
3. Tạo `KEYSTORE_PASSWORD`: dán nội dung tệp `KEYSTORE_PASSWORD.txt`.
4. Cất tệp `hyperwidget.jks` và mật khẩu ở nơi an toàn (Drive cá nhân…). Mất khóa thì các bản sau
   không cài đè được nữa.

Chưa có secret thì workflow vẫn build được nhưng mỗi bản mang chữ ký khác (sẽ có cảnh báo trong Actions).
Lần đầu chuyển sang khóa cố định cần gỡ bản cũ một lần; từ đó về sau cứ cài đè.

## Cấu trúc mã
- `Style.kt` – bảng màu (Light / Dark / Kính) và màu nhấn.
- `Renderer.kt` – `Snapshot` tính dữ liệu một lần, vẽ cho mọi widget.
- `CalendarWidget.kt` – widget lịch tháng.
- `Weather.kt` – gọi Open-Meteo, theo vị trí gần nhất mà hệ thống có sẵn (không tốn pin).
- `Providers.kt` – WorkManager (30 phút/lần, bỏ qua nếu dữ liệu còn mới), các widget provider.
- `MainActivity.kt` – màn hình cài đặt kiểu iOS Settings.
- `Lunar.kt` – thuật toán âm lịch Hồ Ngọc Đức (UTC+7).
- `Holidays.kt` – ngày lễ dương lịch và âm lịch.
- `app/src/test` – kiểm thử âm lịch (Tết, tháng nhuận, năm lệch Trung Quốc) và ngày lễ; CI chạy trước khi build.
