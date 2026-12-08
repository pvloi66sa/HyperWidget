package com.hyperwidget

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.Date

/**
 * Màn hình cài đặt theo phong cách Settings của iOS:
 * tiêu đề lớn, các nhóm thẻ bo góc, xem trước widget trực tiếp ở đầu trang.
 */
class MainActivity : Activity() {
    private val sp by lazy { Prefs.sp(this) }
    private val night by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private lateinit var previews: LinearLayout
    private lateinit var gpsSwitch: Switch
    private lateinit var cityRow: View
    private lateinit var cityValue: TextView
    private lateinit var locFooter: TextView
    private lateinit var wxFooter: TextView
    private lateinit var batteryValue: TextView
    private val segments = mutableListOf<TextView>()
    private val swatches = mutableListOf<View>()

    // Một lần lưu có thể đổi nhiều khoá: gom lại để chỉ vẽ lại một lần.
    private val refreshTask = Runnable { refresh() }
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != "cal_off") runOnUiThread {
            window.decorView.removeCallbacks(refreshTask)
            window.decorView.postDelayed(refreshTask, 60)
        }
    }

    // ---------- Vòng đời ----------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        if (!night) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(40))
        }
        page.addView(text("Widget Studio", 34f, color(R.color.label), Typeface.DEFAULT_BOLD).apply {
            setPadding(dp(4), 0, 0, 0)
        })
        val hint = if (canPin) "Chạm “＋ Thêm” dưới mẫu bạn thích để đưa ra màn hình chính."
        else "Nhấn giữ màn hình chính → Widget → Widget Studio"
        page.addView(text(hint, 15f, color(R.color.label2)).apply {
            setPadding(dp(4), dp(4), 0, 0)
        })

        page.addView(previewStrip())

        // HyperOS: đặt lên đầu vì quyết định widget có cập nhật đúng giờ hay không.
        batteryValue = text("", 17f, color(R.color.label2))
        page.addView(section(
            "Chạy ổn định trên HyperOS",
            row("Tự khởi động", text("Mở", 17f, color(R.color.label2)), chevron = true) { openAutostart() },
            row("Pin không hạn chế", batteryValue, chevron = true) { openBattery() }
        ))
        page.addView(footer(
            "Bật cả hai để widget đổi ngày âm đúng nửa đêm và thời tiết tự làm mới. " +
                "Có thể khoá app trong đa nhiệm (kéo thẻ app xuống) cho chắc chắn."
        ))

        // Vị trí
        gpsSwitch = Switch(this)
        gpsSwitch.isChecked = sp.getBoolean("gps", false)
        gpsSwitch.setOnCheckedChangeListener { _, on ->
            if (on) locate() else {
                sp.edit().putBoolean("gps", false).apply()
                Scheduler.refreshNow(this)
            }
        }
        cityValue = text("", 17f, color(R.color.label2))
        cityRow = row("Thành phố", cityValue, chevron = true) { pickCity() }
        locFooter = footer("")
        page.addView(section("Vị trí thời tiết", row("Dùng vị trí hiện tại", gpsSwitch), cityRow))
        page.addView(locFooter)

        // Giao diện
        page.addView(section("Giao diện", segmented(), accentRow()))
        page.addView(footer("“Tự động” đổi sáng/tối theo máy. “Kính” trong suốt, hợp với mọi hình nền."))

        // Lịch tháng
        val lunarSwitch = Switch(this).apply {
            isChecked = sp.getBoolean("cal_lunar", true)
            setOnCheckedChangeListener { _, on -> sp.edit().putBoolean("cal_lunar", on).apply() }
        }
        page.addView(section("Lịch tháng", row("Hiện ngày âm trong ô", lunarSwitch)))

        // Thời tiết
        val updateBtn = text("Cập nhật ngay", 17f, color(R.color.tint))
        page.addView(section("Thời tiết", row(updateBtn) {
            if (sp.getBoolean("gps", false)) locate() else Scheduler.refreshNow(this)
            Toast.makeText(this, "Đang cập nhật…", Toast.LENGTH_SHORT).show()
        }))
        wxFooter = footer("")
        page.addView(wxFooter)


        setContentView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(page)
        })
        Scheduler.ensure(this)
        Scheduler.refreshIfStale(this)
    }

    override fun onResume() {
        super.onResume()
        sp.registerOnSharedPreferenceChangeListener(prefListener)
        refresh()
    }

    override fun onPause() {
        sp.unregisterOnSharedPreferenceChangeListener(prefListener)
        window.decorView.removeCallbacks(refreshTask)
        super.onPause()
    }

    /** Đồng bộ toàn bộ giao diện + widget ngoài màn hình chính với cài đặt hiện tại. */
    private fun refresh() {
        val gps = sp.getBoolean("gps", false)
        cityValue.text = Weather.selectedCity(sp).name.substringBefore(",")
        cityRow.alpha = if (gps) 0.4f else 1f
        cityRow.isEnabled = !gps
        locFooter.text = if (gps) "Đang dùng vị trí: " + sp.getString("gname", "đang xác định…")
        else "Thời tiết lấy theo thành phố đã chọn."

        val ts = sp.getLong("ts", 0)
        wxFooter.text = if (ts == 0L) "Chưa có dữ liệu. Nguồn: Open-Meteo."
        else "Cập nhật lúc ${DateFormat.getTimeFormat(this).format(Date(ts))} · Nguồn: Open-Meteo. Tự làm mới mỗi 30 phút."

        val unrestricted = (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
        batteryValue.text = if (unrestricted) "Đã bật" else "Chưa bật"
        batteryValue.setTextColor(if (unrestricted) color(R.color.green) else 0xFFFF9500.toInt())

        val theme = Style.theme(sp)
        segments.forEachIndexed { i, v ->
            val on = Style.THEMES[i].second == theme
            v.background = if (on) rounded(color(R.color.seg_on), 7f) else null
            v.elevation = if (on) dp(1).toFloat() else 0f
            v.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val acc = Style.accent(sp)
        swatches.forEachIndexed { i, v -> v.background = swatch(accentColors()[i], i == acc) }

        Renderer.updateAll(this)
        renderPreviews()
    }

    // ---------- Xem trước widget ----------

    private class Preview(val name: String, val w: Int, val h: Int, val cls: Class<*>)

    private val previewList = listOf(
        Preview("Tối giản", 300, 150, W1::class.java),
        Preview("Chi tiết", 300, 150, W2::class.java),
        Preview("Lịch âm", 300, 150, W3::class.java),
        Preview("Lịch tháng", 160, 160, W6::class.java),
        Preview("Dọc", 150, 300, W4::class.java),
        Preview("Dải mini", 300, 72, W5::class.java)
    )

    private fun previewStrip(): View {
        previews = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), 0, dp(4), 0)
        }
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply {
                topMargin = dp(20)
                marginStart = -dp(16)
                marginEnd = -dp(16)
            }
            setPadding(dp(12), 0, dp(12), 0)
            addView(previews)
        }
    }

    private fun renderPreviews() {
        previews.removeAllViews()
        val s = Snapshot(this)
        val p = Style.palette(this)
        val frameH = dp(324)
        for (item in previewList) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(6); marginEnd = dp(6) }
            }
            // "Hình nền" giả lập để thấy rõ cả ba giao diện, nhất là Kính.
            val wall = FrameLayout(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF5B6CF0.toInt(), 0xFFB36BE0.toInt(), 0xFFF08A7E.toInt())
                ).apply { cornerRadius = dp(22).toFloat() }
                layoutParams = LinearLayout.LayoutParams(dp(item.w) + dp(40), frameH)
            }
            val rv = Renderer.view(this, Renderer.spec(item.cls).main, s, p)
            try {
                val v = rv.apply(this, wall)
                wall.addView(v, FrameLayout.LayoutParams(dp(item.w), dp(item.h), Gravity.CENTER))
            } catch (e: Exception) {
                // Nếu máy không dựng được bản xem trước thì bỏ qua, không ảnh hưởng widget thật.
            }
            // Lớp phủ chặn thao tác chạm vào bản xem trước.
            wall.addView(View(this).apply { isClickable = true }, FrameLayout.LayoutParams(MATCH, MATCH))
            card.addView(wall)
            card.addView(text(item.name, 13f, color(R.color.label2)).apply { setPadding(0, dp(8), 0, 0) })
            if (canPin) card.addView(text("＋ Thêm", 14f, color(R.color.tint), Typeface.DEFAULT_BOLD).apply {
                background = rounded(color(R.color.fill), 14f)
                setPadding(dp(14), dp(5), dp(14), dp(5))
                layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(6) }
                setOnClickListener { pin(item.cls) }
            })
            previews.addView(card)
        }
    }

    private val canPin by lazy { AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported }

    /** Đưa widget thẳng ra màn hình chính; launcher sẽ hỏi xác nhận. */
    private fun pin(cls: Class<*>) {
        val ok = try {
            AppWidgetManager.getInstance(this).requestPinAppWidget(ComponentName(this, cls), null, null)
        } catch (e: Exception) {
            false
        }
        if (!ok) Toast.makeText(this, "Launcher chưa cho thêm tự động. Hãy nhấn giữ màn hình chính → Widget.", Toast.LENGTH_LONG).show()
    }

    // ---------- Giao diện: segmented control & màu nhấn ----------

    private fun segmented(): View {
        val seg = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(color(R.color.fill), 9f)
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        segments.clear()
        for ((name, value) in Style.THEMES) {
            val b = text(name, 14f, color(R.color.label)).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, dp(30), 1f)
                setOnClickListener { sp.edit().putInt("theme", value).apply() }
            }
            segments.add(b)
            seg.addView(b)
        }
        return LinearLayout(this).apply {
            setPadding(dp(16), dp(10), dp(16), dp(10))
            addView(seg, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    private fun accentColors() = if (night) Style.ACC_DARK else Style.ACC_LIGHT

    private fun accentRow(): View {
        val dots = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        swatches.clear()
        accentColors().forEachIndexed { i, _ ->
            val v = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginStart = dp(10) }
                setOnClickListener { sp.edit().putInt("acc", i).apply() }
            }
            swatches.add(v)
            dots.addView(v)
        }
        return row("Màu nhấn", dots)
    }

    /** Chấm màu; khi được chọn có thêm vòng viền ngoài như iOS. */
    private fun swatch(c: Int, selected: Boolean): Drawable {
        val fill = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
        if (!selected) return LayerDrawable(arrayOf<Drawable>(fill)).apply { setLayerInset(0, dp(3), dp(3), dp(3), dp(3)) }
        val ring = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), c) }
        return LayerDrawable(arrayOf<Drawable>(ring, fill)).apply { setLayerInset(1, dp(5), dp(5), dp(5), dp(5)) }
    }

    // ---------- HyperOS: tự khởi động & pin ----------

    private fun appDetails() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))

    /** Mở lần lượt từng màn hình, cái nào máy có thì dùng cái đó. */
    private fun openFirst(vararg intents: Intent) {
        for (i in intents) {
            try {
                startActivity(i)
                return
            } catch (e: Exception) {
                // Không có trên máy này (không phải Xiaomi, hoặc ROM khác) → thử cái tiếp theo.
            }
        }
    }

    private fun openAutostart() = openFirst(
        Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        appDetails()
    )

    /** Chưa bật: hiện hộp thoại chuẩn của Android. Đã bật: mở mục Tiết kiệm pin riêng của Xiaomi. */
    private fun openBattery() {
        val miui = Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
            .putExtra("package_name", packageName)
            .putExtra("package_label", getString(R.string.app_name))
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) openFirst(miui, appDetails())
        else openFirst(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")),
            miui, appDetails()
        )
    }

    // ---------- Vị trí ----------

    /** Danh sách thành phố có sẵn + thành phố đã tìm (nếu có) + dòng "Tìm thành phố khác…". */
    private fun pickCity() {
        val presets = Weather.CITIES.map { it.name }
        val custom = if (sp.getInt("city", 0) < 0) Weather.selectedCity(sp).name else null
        val items = (presets + listOfNotNull(custom) + "Tìm thành phố khác…").toTypedArray()
        val checked = if (custom != null) presets.size else sp.getInt("city", 0)
        AlertDialog.Builder(this)
            .setTitle("Thành phố")
            .setSingleChoiceItems(items, checked) { d, which ->
                d.dismiss()
                when {
                    which < presets.size -> saveCity(which, null)
                    which == items.size - 1 -> searchCity()
                }
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    private fun saveCity(index: Int, city: City?) {
        val e = sp.edit().putInt("city", index)
        if (city != null) e.putString("cname", city.name).putFloat("clat", city.lat.toFloat()).putFloat("clon", city.lon.toFloat())
        e.apply()
        Scheduler.refreshNow(this)
    }

    private fun searchCity() {
        val input = EditText(this).apply {
            hint = "Ví dụ: Phú Quốc, Sa Pa, Tokyo"
            setSingleLine()
        }
        val box = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Tìm thành phố")
            .setView(box)
            .setPositiveButton("Tìm") { _, _ -> runSearch(input.text.toString()) }
            .setNegativeButton("Huỷ", null)
            .show()
        input.requestFocus()
    }

    private fun runSearch(q: String) {
        if (q.isBlank()) return
        Toast.makeText(this, "Đang tìm…", Toast.LENGTH_SHORT).show()
        Thread {
            val found = runCatching { Weather.search(q) }.getOrDefault(emptyList())
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (found.isEmpty()) {
                    Toast.makeText(this, "Không tìm thấy “$q”", Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                AlertDialog.Builder(this)
                    .setTitle("Chọn nơi")
                    .setItems(found.map { it.name }.toTypedArray()) { _, i -> saveCity(-1, found[i]) }
                    .setNegativeButton("Huỷ", null)
                    .show()
            }
        }.start()
    }

    private fun locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), REQ_LOC)
            return
        }
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val last = Weather.bestLastKnown(lm)
        if (last != null && System.currentTimeMillis() - last.time < 10 * 60 * 1000) {
            useLocation(last)
            return
        }
        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> null
        }
        if (provider == null) {
            if (last != null) return useLocation(last)
            Toast.makeText(this, "Hãy bật dịch vụ vị trí của máy", Toast.LENGTH_LONG).show()
            gpsSwitch.isChecked = false
            return
        }
        locFooter.text = "Đang xác định vị trí…"
        try {
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(provider, object : LocationListener {
                override fun onLocationChanged(l: Location) = useLocation(l)
                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
            }, Looper.getMainLooper())
        } catch (e: SecurityException) {
            gpsSwitch.isChecked = false
        }
    }

    private fun useLocation(l: Location) {
        if (!gpsSwitch.isChecked) return          // người dùng đã tắt trong lúc chờ vị trí
        sp.edit().putBoolean("gps", true)
            .putFloat("glat", l.latitude.toFloat())
            .putFloat("glon", l.longitude.toFloat())
            .putString("gname", "%.2f, %.2f".format(java.util.Locale.US, l.latitude, l.longitude))
            .apply()
        Scheduler.refreshNow(this)
        Thread {
            Weather.geocode(this, l)?.let { sp.edit().putString("gname", it).apply() }
        }.start()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (code != REQ_LOC) return
        if (results.any { it == PackageManager.PERMISSION_GRANTED }) locate()
        else {
            Toast.makeText(this, "Chưa được cấp quyền vị trí", Toast.LENGTH_LONG).show()
            gpsSwitch.isChecked = false
        }
    }

    // ---------- Khối dựng giao diện kiểu iOS ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun color(id: Int) = getColor(id)

    private fun rounded(c: Int, r: Float) = GradientDrawable().apply {
        setColor(c)
        cornerRadius = r * resources.displayMetrics.density
    }

    private fun text(t: String, size: Float, c: Int, face: Typeface? = null) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(c)
        if (face != null) typeface = face
    }

    private fun footer(t: String) = text(t, 13f, color(R.color.label2)).apply {
        setPadding(dp(16), dp(8), dp(16), 0)
        setLineSpacing(0f, 1.15f)
    }

    /** Nhóm: tiêu đề nhỏ viết hoa + thẻ bo góc chứa các hàng, ngăn bằng đường kẻ mảnh. */
    private fun section(title: String, vararg rows: View): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(text(title.uppercase(), 13f, color(R.color.label2)).apply {
            setPadding(dp(16), dp(28), dp(16), dp(7))
        })
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(color(R.color.card), 12f)
            clipToOutline = true
        }
        rows.forEachIndexed { i, r ->
            if (i > 0) card.addView(View(this).apply {
                setBackgroundColor(color(R.color.separator))
                layoutParams = LinearLayout.LayoutParams(MATCH, 1).apply { marginStart = dp(16) }
            })
            card.addView(r)
        }
        box.addView(card)
        return box
    }

    /** Hàng 44dp: nhãn bên trái, phần phụ (switch/giá trị) bên phải, có thể kèm dấu ›. */
    private fun row(label: String, trailing: View?, chevron: Boolean = false, onClick: (() -> Unit)? = null): View =
        row(text(label, 17f, color(R.color.label)).apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }, trailing, chevron, onClick)

    private fun row(lead: View, trailing: View? = null, chevron: Boolean = false, onClick: (() -> Unit)? = null): View {
        val r = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(16), dp(6), dp(14), dp(6))
        }
        if (lead.layoutParams == null) lead.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        r.addView(lead)
        if (trailing != null) r.addView(trailing)
        if (chevron) r.addView(text("›", 22f, color(R.color.separator)).apply { setPadding(dp(10), 0, 0, dp(2)) })
        if (onClick != null) {
            r.background = RippleDrawable(ColorStateList.valueOf(color(R.color.press)), null, ColorDrawable(0xFFFFFFFF.toInt()))
            r.setOnClickListener { onClick() }
        }
        return r
    }

    companion object {
        private const val REQ_LOC = 7
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
