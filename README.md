# HyperWidget

Bộ **35 widget** cho điện thoại Xiaomi chạy **HyperOS**, có lịch âm Việt Nam, thời tiết với nền trời thay đổi theo thời tiết, công tắc nhanh, phím tắt Xiaomi, ghi chú, việc cần làm, nhạc… kèm một ứng dụng để chọn giao diện và quản lý nội dung hiển thị trên widget.

<p>
<img src="docs/widgets-clock.webp" width="49%"> <img src="docs/widgets-weather.webp" width="49%">
<img src="docs/widgets-system.webp" width="49%"> <img src="docs/widgets-tools.webp" width="49%">
</p>

## Danh sách widget

| Nhóm | Widget |
|---|---|
| **Ngăn xếp** | Ngăn xếp 2×2 · 4×2 · 4×4: gộp nhiều widget cùng cỡ vào một ô, chạm cột chấm bên phải để chuyển thẻ; tự đổi thẻ lần lượt hoặc “thông minh” theo hoàn cảnh (chọn ở *Nội dung → Ngăn xếp tiện ích*) |
| **Đồng hồ & Lịch** | Đồng hồ & Thời tiết 4×2 · Tổng quan hôm nay 4×2 · Lịch âm (can chi, tiết khí, giờ hoàng đạo) 4×2 · Lịch âm mini (pha mặt trăng) 2×2 · Đồng hồ xếp chồng 2×2 · Đồng hồ kim 2×2 · Lịch tháng âm dương 4×4 · Lịch tháng mini 2×2 · Lịch ngày (dương + âm) 2×2 · Lịch bloc kèm ca dao mỗi ngày 2×3 · Đồng hồ dọc 2×4 · Dải mini 4×1 · Giờ thế giới 4×2 |
| **Thời tiết** | Thời tiết 4×2 (dự báo theo giờ) · Thời tiết nhỏ 2×2 · Dự báo 7 ngày (cảnh báo mưa, mặt trời mọc/lặn, UV) 4×4 · Chất lượng không khí (AQI, PM2.5) 2×2 |
| **Hệ thống** | Pin 2×2 · Hệ thống (pin, RAM, bộ nhớ, nút Dọn dẹp) 4×2 · Công tắc nhanh 4×2 · Phím tắt Xiaomi 4×2 · Phím tắt mini 4×1 · Thời gian sử dụng 4×2 |
| **Tiện ích** | Ghi chú dán màu 2×2 · Việc cần làm 2×2 · Đếm ngược (Tết hoặc ngày bạn chọn) 2×2 · Sự kiện sắp tới 4×2 · Lịch trình (lấy từ ứng dụng Lịch) 4×2 |
| **Giải trí & Liên lạc** | Trình phát nhạc (bìa album, điều khiển) 4×2 · Liên hệ nhanh 4×1 · Khung ảnh 2×2 · Thanh tìm kiếm 4×1 |

Một số điểm đáng chú ý:

- **Thời tiết sống động**: nền widget là bầu trời vẽ theo thời tiết và giờ trong ngày (sáng, hoàng hôn vàng cam trong 1 giờ quanh lúc mặt trời mọc/lặn, đêm có sao), mây mềm, sương mù, mưa, tuyết, giông. Trên widget có hiệu ứng động: mưa rơi, tuyết bay, sao lấp lánh, nắng tỏa, mây trôi, chớp giông (tắt ở *Giao diện → Hiệu ứng động* nếu muốn tiết kiệm pin).
- **Màn hình Thời tiết** (chạm vào widget thời tiết): bầu trời chuyển động toàn màn hình, dự báo theo giờ dạng đường nhiệt độ, 7 ngày với thanh biên độ, cảm giác/độ ẩm/gió/UV/AQI/khả năng mưa, cung mặt trời mọc–lặn.
- **Lịch vạn niên** (tab *Lịch* trong app): lịch tháng âm dương đánh dấu ngày hoàng đạo; xem từng ngày (kèm dự báo thời tiết nếu trong 7 ngày tới): tốt/xấu, ngày hoàng đạo/hắc đạo (12 vị thần), trực và việc nên làm/kiêng, tuổi xung, giờ hoàng đạo, tiết khí; đổi ngày âm sang dương (tra ngày giỗ). Các widget lịch âm cũng ghi Hoàng đạo/Hắc đạo.
- **Nhắc nhở thông minh**: Mùng 1 & Rằm (tối hôm trước và sáng hôm đó), sinh nhật/ngày giỗ theo âm lịch và lễ Tết, bản tin thời tiết buổi sáng (nhiệt độ, mưa, không khí, ngày tốt xấu), cảnh báo sắp mưa trong 2 giờ tới. Bật/tắt ở *Thiết lập → Nhắc nhở*.
- **Thời tiết theo vị trí thật**: khi bật “Theo vị trí hiện tại” và chọn quyền Vị trí *Cho phép mọi lúc*, vị trí tự cập nhật theo chu kỳ đã chọn (30 phút – 4 giờ) và ngay khi bạn di chuyển trên 2 km, kể cả khi không mở app.
- **Việc cần làm có hạn & nhắc giờ**: chọn nhanh *Tối nay*, *Sáng mai* hoặc ngày giờ bất kỳ; đến giờ có thông báo kèm nút **✓ Xong**; việc quá hạn hiện màu đỏ trên widget.
- **Đếm ngược riêng từng widget**: chạm vào widget Đếm ngược để chọn Tết, sự kiện của bạn hoặc một ngày lễ cho riêng widget đó.
- **Hoạt động nền** (Thiết lập): xem lần cuối app chạy nền, cập nhật thời tiết và vị trí; cảnh báo khi HyperOS chặn, có nút *Chạy thử ngay*.
- **Sao lưu & khôi phục** (Thiết lập → Dữ liệu): lưu ghi chú, việc cần làm, sự kiện, liên hệ, phím tắt và cài đặt ra một tệp .json để chuyển máy (không gồm ảnh).
- **5 kiểu giao diện**: Kính mờ (màu chữ tự đổi theo độ sáng của hình nền), Sáng, Tối, Tự động, Màu hình nền. Chỉnh được độ đậm của nền và chọn 8 màu nhấn.
- **Âm lịch Việt Nam** theo thuật toán Hồ Ngọc Đức (múi giờ UTC+7): can chi, tháng đủ/thiếu, tháng nhuận, tiết khí, giờ hoàng đạo, các ngày lễ âm và dương lịch, đếm ngược đến Tết.
- **Thời tiết kết hợp nhiều nguồn** (miễn phí, không cần tài khoản): nhiệt độ theo mô hình tốt nhất của Open-Meteo cho từng nơi, chỉ báo mưa khi đa số 4 mô hình ECMWF, ICON, GFS, UKMO cùng dự báo mưa, và độ mạnh của mưa tính theo lượng mưa (mm) thay vì nhãn của từng mô hình. Đối chiếu 7 ngày (12/2026) với trạm Nội Bài, Đà Nẵng, Tân Sơn Nhất: nhiệt độ lệch trung bình 1,0°C; báo mưa/không mưa đúng 88% số giờ, so với 75% khi chỉ dùng một nguồn (số lần báo mưa mà không mưa giảm từ 93 xuống 24). Biểu tượng ngày thể hiện thời tiết phần lớn ban ngày, không phải giờ xấu nhất. Đổi nguồn ở *Nội dung → Vị trí thời tiết → Nguồn dự báo*.
- **Hiệu chỉnh theo trạm đo thật**: nếu trong vòng 60 km có trạm khí tượng sân bay (Nội Bài, Cát Bi, Vân Đồn, Phú Bài, Đà Nẵng, Cam Ranh, Tân Sơn Nhất, Cần Thơ, Phú Quốc…), nhiệt độ và trời mưa/tạnh hiện tại lấy theo số đo thực tế, chênh lệch giảm dần trong vài giờ tới. Bỏ qua trạm chênh độ cao lớn (ví dụ Liên Khương với Đà Lạt).
- **Không bao giờ hiện dữ liệu cũ như mới**: nếu lần tải gần nhất đã cũ, nhiệt độ hiện tại được lấy từ dự báo theo giờ cho đúng thời điểm, ngày đã qua bị bỏ, và widget ghi rõ “· 3 giờ trước”. Khi Open-Meteo quá tải hoặc lỗi (thường gặp với mạng di động dùng chung địa chỉ IP), app tự chuyển sang MET Norway (Viện Khí tượng Na Uy).
- Chọn vị trí theo GPS hoặc tìm thành phố bất kỳ; có nhiệt độ theo giờ, 7 ngày, lượng mưa, AQI.
- **Phím tắt Xiaomi**: Dọn dẹp, Bảo mật, Quét mã, Ghi âm, Mi Home, Mi Remote, Chủ đề… cùng Zalo, MoMo, Shopee, Grab. Nếu máy không có ứng dụng Xiaomi tương ứng, widget mở ứng dụng thay thế.
- **Đồng bộ tức thì** (bản đầy đủ): khi bật "Truy cập thông báo", widget pin, công tắc và nhạc cập nhật ngay khi trạng thái thay đổi. Ứng dụng không đọc nội dung thông báo. Bản tiêu chuẩn tự cập nhật mỗi 15 phút và ngay khi bạn chạm vào widget.
- **Không quảng cáo, không thu thập dữ liệu.** Ghi chú, việc cần làm và ảnh chỉ lưu trên điện thoại.

<p>
<img src="docs/app-0_widgets.webp" width="24%"> <img src="docs/app-1_style.webp" width="24%"> <img src="docs/app-sub_events.webp" width="24%"> <img src="docs/app-3_settings.webp" width="24%">
</p>

<p>
<img src="docs/app-sub_weather.webp" width="32%"> <img src="docs/weather-scenes.webp" width="64%">
</p>

## Tải và cài APK (không cần Android Studio)

1. Vào tab **Actions** của repo → chọn lần chạy **Build APK** mới nhất có dấu ✓ xanh (hoặc bấm **Run workflow** để build lại).
2. Ở mục **Artifacts**, tải **HyperWidget-apk** rồi giải nén. Bên trong có 2 file:
   - `HyperWidget-<phiên bản>.apk`: **bản tiêu chuẩn**, nên dùng. Cài được bình thường, không bị Play Protect chặn.
   - `HyperWidget-<phiên bản>-day-du.apk`: **bản đầy đủ**, có thêm bìa album và tên bài hát trên widget nhạc, đồng bộ widget tức thì, gọi điện trực tiếp từ Liên hệ nhanh.
3. Chép file vào điện thoại và cài (cho phép cài từ nguồn không xác định).

   - `HyperWidget-<phiên bản>-xep-chong-thu-nghiem.apk`: **bản thử nghiệm**, xem mục *Xếp chồng gốc của HyperOS* bên dưới.

> Các bản dùng chung tên gói và khóa ký nên cài đè qua lại được. Dữ liệu và widget đã đặt vẫn giữ nguyên.

### Bị Google Play Protect chặn?

Ở Việt Nam, Google bật tính năng chống lừa đảo: Play Protect **chặn cài** mọi APK tải ngoài CH Play nếu ứng dụng xin quyền **Truy cập thông báo** (cùng nhóm với đọc SMS, Trợ năng). Bản đầy đủ dùng quyền này cho widget nhạc và đồng bộ tức thì nên có thể bị chặn. **Bản tiêu chuẩn đã bỏ quyền này**, cùng quyền Gọi điện và quyền xem mọi ứng dụng, nên cài được bình thường.

- Nếu Play Protect chỉ cảnh báo, chọn **Thông tin chi tiết → Vẫn cài đặt**.
- Muốn dùng bản đầy đủ mà bị chặn: cài bằng máy tính qua `adb install HyperWidget-<phiên bản>-day-du.apk`, hoặc tạm tắt *CH Play → Play Protect → ⚙ → Quét ứng dụng bằng Play Protect* rồi cài, cài xong bật lại.

> **Lần đầu cập nhật từ bản cũ (Widget Studio 1.0):** hãy **gỡ bản cũ trước**, vì bản mới được ký bằng khóa khác. Từ bản 2.0 trở đi APK luôn được ký bằng cùng một khóa (`keystore/`), nên các lần cập nhật sau chỉ cần cài đè và widget trên màn hình chính vẫn giữ nguyên.

### Xếp chồng widget

HyperOS 4 cho kéo một widget đè lên widget cùng cỡ để xếp chồng, nhưng chỉ áp dụng cho widget có trong kho widget của Xiaomi (do Xiaomi duyệt và phát từ máy chủ). Widget của ứng dụng cài ngoài như HyperWidget không được hệ thống cho xếp chồng. Có hai cách:

1. **Ngăn xếp của HyperWidget (khuyên dùng, chạy trên mọi máy):** thêm widget *Ngăn xếp 2×2*, *4×2* hoặc *4×4*, chọn và sắp xếp thẻ ở *Nội dung → Ngăn xếp tiện ích*, chạm cột chấm bên phải để chuyển thẻ.
   - *Tự đổi thẻ*: **Lần lượt** (khoảng 15 phút một lần) hoặc **Thông minh**: đang nghe nhạc thì hiện Nhạc, sắp có lịch hẹn thì hiện Lịch trình, đang sạc hoặc pin yếu thì hiện Pin, buổi sáng hiện Thời tiết, buổi tối hiện Việc cần làm.
   - *Vuốt để chuyển* (thử nghiệm): vuốt lên/xuống để đổi thẻ; ở chế độ này chạm vào thẻ chỉ mở màn hình tương ứng. Nếu widget trống, chọn lại “Chạm cột chấm”.
2. **Xếp chồng gốc (thử nghiệm, chưa kiểm chứng):** bản `-xep-chong-thu-nghiem` gắn nhãn widget Xiaomi (`miuiWidget`) cho các widget cỡ 2×2, 4×2, 4×4. Theo các lập trình viên đã thử, widget có nhãn này mới xếp chồng được, nhưng sẽ **không còn hiện trong danh sách chọn widget**. Vì vậy làm theo thứ tự:
   1. Cài bản tiêu chuẩn, đặt các widget muốn xếp chồng ra màn hình chính.
   2. Cài đè bản `-xep-chong-thu-nghiem`.
   3. Nhấn giữ một widget, kéo đè lên widget cùng cỡ để tạo chồng.
   4. Muốn thêm widget mới: cài lại bản tiêu chuẩn, đặt widget, rồi cài lại bản thử nghiệm.

   Nếu widget biến mất hoặc báo lỗi, cài lại bản tiêu chuẩn rồi đặt lại widget. Tính năng xếp chồng còn phụ thuộc phiên bản Trình khởi chạy (Launcher) và Kho ứng dụng (App Vault) trên máy.

## Thêm widget

- Trong ứng dụng, mở tab **Widget** → bấm **Thêm** ở widget muốn dùng. Hoặc:
- Ở màn hình chính, chụm hai ngón tay hoặc nhấn giữ vào khoảng trống → **Widget** → **HyperWidget** → kéo widget ra.

## Thiết lập để widget chạy ổn định trên HyperOS

HyperOS hạn chế ứng dụng chạy nền khá mạnh, có thể khiến widget đứng giờ hoặc không cập nhật thời tiết. Tab **Thiết lập** trong ứng dụng có nút mở thẳng từng mục:

1. **Tự khởi động**: bật cho HyperWidget.
2. **Tiết kiệm pin**: chọn *Không giới hạn*.
3. **Quyền khác**: bật *Hiển thị cửa sổ khi chạy nền*, để chạm vào widget luôn mở được màn hình tương ứng.
4. Khóa HyperWidget trong Đa nhiệm (nhấn giữ thẻ ứng dụng → biểu tượng ổ khóa).

Để thời tiết đi theo bạn khi di chuyển: *Nội dung → Vị trí thời tiết* → bật **Theo vị trí hiện tại** → bấm **Bật** ở mục “Cập nhật vị trí khi không mở app” và chọn **Cho phép mọi lúc**. Ứng dụng ưu tiên dùng lại vị trí mà ứng dụng khác (Bản đồ, Grab…) vừa lấy nên gần như không tốn pin.

Những quyền sau là tùy chọn, chỉ cấp khi cần đến widget tương ứng: Thông báo (nhắc nhở), Vị trí, Lịch, Dữ liệu sử dụng, Không làm phiền, Sửa cài đặt hệ thống (bản đầy đủ có thêm Truy cập thông báo và Gọi điện).

## Dành cho người phát triển

- Android Gradle Plugin 9.5, Gradle 9.9 (dùng `./gradlew`), compileSdk Android 17 (37.2), minSdk 31, targetSdk 37, JDK 21.
- Widget dùng `RemoteViews` thuần (layout trong `app/src/main/res/layout/w_*.xml`, phần vẽ trong `app/src/main/java/com/hyperwidget/widget/`). Ứng dụng đi kèm viết bằng Jetpack Compose.
- Ba bản build (product flavor): `std` (tiêu chuẩn), `full` (đầy đủ, khai báo thêm `LiveService` và `CALL_PHONE` trong `app/src/full/AndroidManifest.xml`) và `miui` (thử nghiệm: `std` cộng nhãn widget Xiaomi trong `app/src/miui/AndroidManifest.xml`).
- Build: `./gradlew assembleStdRelease assembleFullRelease assembleMiuiRelease` (APK nằm ở `app/build/outputs/apk/<std|full|miui>/release/`).
- Kiểm thử: `./gradlew testStdDebugUnitTest`. `LunarTest` kiểm tra âm lịch. `WidgetSnapshots` và `AppSnapshots` dùng Robolectric để chụp ảnh toàn bộ widget và màn hình ứng dụng vào thư mục `snapshots-out/`, xem được giao diện mà không cần điện thoại.
- `keystore/hyperwidget.jks` (mật khẩu `hyperwidget`) là khóa ký cho bản cài ngoài (sideload), giúp các lần cập nhật cài đè được lên nhau. Đừng dùng khóa này nếu phát hành lên cửa hàng ứng dụng.
