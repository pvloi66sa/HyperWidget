package com.hyperwidget.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperwidget.BuildConfig
import com.hyperwidget.R
import com.hyperwidget.data.Agenda
import com.hyperwidget.data.Device
import com.hyperwidget.widget.Kind
import com.hyperwidget.widget.MediaW
import com.hyperwidget.widget.Widgets

fun Context.tryStart(vararg intents: Intent): Boolean {
    for (i in intents) try {
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true
    } catch (e: Exception) {
    }
    toast("Không mở được cài đặt này trên máy")
    return false
}

private fun Context.appDetails() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))

@Composable
fun SettingsScreen(a: MainActivity, v: Int) {
    val pkg = a.packageName
    val loc = remember(v) { Locator.granted(a) }
    val cal = remember(v) { Agenda.granted(a) }
    val notif = remember(v) { MediaW.listenerGranted(a) }
    val usage = remember(v) { Device.usageAccess(a) }
    val dnd = remember(v) { Device.dndAccess(a) }
    val write = remember(v) { Settings.System.canWrite(a) }
    val call = remember(v) { a.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED }
    val battery = remember(v) { (a.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(pkg) }
    val installed = remember(v) { Widgets.installed(a) }

    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { a.bump() }

    @Composable
    fun status(ok: Boolean, onFix: () -> Unit) {
        if (ok) Pill("Đã bật", H.good) else Pill("Cấp quyền", H.accent, onClick = onFix, filled = true)
    }

    LazyColumn(contentPadding = screenPadding()) {
        item { Header("Thiết lập", "Quyền, tối ưu HyperOS và thông tin") }
        item { SectionTitle("Quyền cho widget") }
        item {
            HCard(padding = 6.dp) {
                ListRow("Vị trí", "Thời tiết theo nơi bạn đang ở", R.drawable.ic_place, Color(0xFF2FA4FF)) {
                    status(loc) { perms.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
                }
                RowDivider()
                ListRow("Lịch", "Widget Lịch trình đọc sự kiện", R.drawable.ic_event, Color(0xFFF5484A)) {
                    status(cal) { perms.launch(arrayOf(Manifest.permission.READ_CALENDAR)) }
                }
                if (BuildConfig.FULL) {
                    RowDivider()
                    ListRow("Truy cập thông báo", "Điều khiển nhạc + đồng bộ widget tức thì (không đọc tin nhắn)", R.drawable.ic_bell, Color(0xFFFF8A00)) {
                        status(notif) { a.tryStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    }
                }
                RowDivider()
                ListRow("Dữ liệu sử dụng", "Widget Thời gian sử dụng", R.drawable.ic_timer, Color(0xFF7C5CFF)) {
                    status(usage) { a.tryStart(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$pkg")), Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                }
                RowDivider()
                ListRow("Không làm phiền", "Công tắc Im lặng / Không làm phiền", R.drawable.ic_moon, Color(0xFF4252D9)) {
                    status(dnd) { a.tryStart(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                }
                RowDivider()
                ListRow("Sửa cài đặt hệ thống", "Công tắc Tự xoay, Độ sáng tự động", R.drawable.ic_rotate, Color(0xFF10AEB8)) {
                    status(write) { a.tryStart(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$pkg"))) }
                }
                if (BuildConfig.FULL) {
                    RowDivider()
                    ListRow("Gọi điện", "Liên hệ nhanh gọi ngay không cần bấm thêm", R.drawable.ic_phone, Color(0xFF1DB876)) {
                        status(call) { perms.launch(arrayOf(Manifest.permission.CALL_PHONE)) }
                    }
                }
            }
        }
        item { SectionTitle("Tối ưu cho HyperOS") }
        item {
            HCard(padding = 6.dp) {
                Text(
                    "HyperOS tiết kiệm pin rất mạnh tay, có thể làm widget đứng giờ, không cập nhật thời tiết. Bật 3 mục dưới đây để widget luôn chuẩn.",
                    color = H.sub, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                )
                ListRow("1. Tự khởi động", "Bảo mật → Ứng dụng → Tự khởi động → bật HyperWidget", R.drawable.ic_rocket, Color(0xFFFF6A00), onClick = {
                    a.tryStart(
                        Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                        a.appDetails(),
                    )
                })
                RowDivider()
                ListRow(
                    "2. Tiết kiệm pin: Không giới hạn",
                    if (battery) "Đã cho phép chạy nền ✓" else "Cho phép widget cập nhật khi tắt màn hình",
                    R.drawable.ic_bolt, Color(0xFF1DB876),
                    onClick = {
                        a.tryStart(
                            Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY").putExtra("package_name", pkg).putExtra("package_label", "HyperWidget"),
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg")),
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                        )
                    },
                )
                RowDivider()
                ListRow("3. Quyền khác", "Bật “Hiển thị cửa sổ khi chạy nền” để chạm widget luôn mở được", R.drawable.ic_shield, Color(0xFF3482FF), onClick = {
                    a.tryStart(
                        Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", pkg),
                        Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", pkg),
                        a.appDetails(),
                    )
                })
                RowDivider()
                ListRow("4. Khóa trong Đa nhiệm", "Mở Đa nhiệm, nhấn giữ thẻ HyperWidget và chọn biểu tượng ổ khóa", R.drawable.ic_lock, Color(0xFF8E98A8))
            }
        }
        item { SectionTitle("Widget") }
        item {
            HCard(padding = 6.dp) {
                ListRow(
                    "Đang dùng ${installed.size} loại widget",
                    if (installed.isEmpty()) "Vào tab Widget để thêm" else installed.joinToString(", ") { it.title },
                    R.drawable.ic_widgets, Color(0xFF3482FF),
                )
                RowDivider()
                ListRow("Làm mới tất cả widget", "Vẽ lại ngay toàn bộ widget trên màn hình", R.drawable.ic_refresh, Color(0xFF10AEB8), onClick = {
                    Thread { Widgets.updateAll(a) }.start()
                    com.hyperwidget.service.Scheduler.weatherNow(a)
                    a.toast("Đang làm mới…")
                })
            }
        }
        item { SectionTitle("Giới thiệu") }
        item {
            HCard {
                Column {
                    Text(
                        "HyperWidget ${a.packageManager.getPackageInfo(pkg, 0).versionName} · " + if (BuildConfig.FULL) "Bản đầy đủ" else "Bản tiêu chuẩn",
                        color = H.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    )
                    if (!BuildConfig.FULL) Text(
                        "Bản tiêu chuẩn không dùng quyền Truy cập thông báo và Gọi điện để Google Play Protect không chặn cài đặt. " +
                            "Widget nhạc điều khiển bằng phím phát/tạm dừng chung; widget pin, công tắc cập nhật mỗi 15 phút hoặc khi chạm.",
                        color = H.sub, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                    Text(
                        "${Kind.entries.size} widget thiết kế cho Xiaomi HyperOS.\n" +
                            "• Thời tiết & không khí: Open-Meteo (miễn phí, không cần tài khoản)\n" +
                            "• Âm lịch Việt Nam: thuật toán Hồ Ngọc Đức (múi giờ UTC+7)\n" +
                            "• Không quảng cáo, không thu thập dữ liệu; mọi ghi chú và ảnh chỉ lưu trên máy.",
                        color = H.sub, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}
