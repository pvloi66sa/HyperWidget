package com.hyperwidget.core

import android.app.DownloadManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.hyperwidget.R
import com.hyperwidget.service.ActionReceiver
import com.hyperwidget.service.LaunchActivity
import com.hyperwidget.ui.MainActivity

/** PendingIntent factory. Every intent gets a unique data URI so PendingIntents never collide. */
object Pi {
    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun launch(ctx: Context, key: String, extra: String = ""): PendingIntent {
        val i = Intent(ctx, LaunchActivity::class.java)
            .setData(Uri.parse("hyper://launch/$key/${Uri.encode(extra)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        return PendingIntent.getActivity(ctx, 0, i, FLAGS)
    }

    fun action(ctx: Context, action: String, arg: String = "", widgetId: Int = 0): PendingIntent {
        val i = Intent(ctx, ActionReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("hyper://act/$action/$widgetId/${Uri.encode(arg)}"))
        return PendingIntent.getBroadcast(ctx, 0, i, FLAGS)
    }

    fun app(ctx: Context, screen: String = "home"): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).setData(Uri.parse("hyper://app/$screen"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(ctx, 0, i, FLAGS)
    }

    fun activity(ctx: Context, key: String, intent: Intent): PendingIntent =
        PendingIntent.getActivity(ctx, key.hashCode(), intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)
}

data class Shortcut(val key: String, val label: String, val icon: Int, val c1: Int, val c2: Int, val appIcon: String? = null)

/** Catalog of one-tap targets, tuned for Xiaomi/HyperOS with generic fallbacks. */
object Shortcuts {
    private fun g(a: Long, b: Long) = a.toInt() to b.toInt()
    private val BLUE = g(0xFF4A8BFF, 0xFF2F62F5)
    private val ORANGE = g(0xFFFFA142, 0xFFFF6A00)
    private val GREEN = g(0xFF3DD68C, 0xFF14A86B)
    private val TEAL = g(0xFF2BD4D9, 0xFF0F9BB5)
    private val PURPLE = g(0xFF9B7BFF, 0xFF6A45F0)
    private val PINK = g(0xFFFF7AA8, 0xFFF0457A)
    private val RED = g(0xFFFF6B5E, 0xFFE8383D)
    private val YELLOW = g(0xFFFFD04D, 0xFFF5A300)
    private val GREY = g(0xFF8E98A8, 0xFF5E6675)
    private val INDIGO = g(0xFF6E86FF, 0xFF4252D9)

    private fun s(key: String, label: String, icon: Int, c: Pair<Int, Int>, app: String? = null) = Shortcut(key, label, icon, c.first, c.second, app)

    val CATALOG = listOf(
        s("cleaner", "Dọn dẹp", R.drawable.ic_clean, ORANGE),
        s("security", "Bảo mật", R.drawable.ic_shield, GREEN),
        s("scanner", "Quét mã", R.drawable.ic_qr, BLUE),
        s("notes", "Ghi chú", R.drawable.ic_note, YELLOW),
        s("recorder", "Ghi âm", R.drawable.ic_mic, RED),
        s("calculator", "Máy tính", R.drawable.ic_calculate, ORANGE),
        s("camera", "Máy ảnh", R.drawable.ic_camera, GREY),
        s("gallery", "Thư viện", R.drawable.ic_gallery, PINK),
        s("files", "Tệp", R.drawable.ic_folder, BLUE),
        s("settings", "Cài đặt", R.drawable.ic_settings, GREY),
        s("alarm", "Báo thức", R.drawable.ic_alarm, INDIGO),
        s("timer", "Hẹn giờ", R.drawable.ic_timer, INDIGO),
        s("calendar", "Lịch", R.drawable.ic_event, RED),
        s("weather", "Thời tiết", R.drawable.ic_sun, TEAL),
        s("compass", "La bàn", R.drawable.ic_compass, TEAL),
        s("themes", "Chủ đề", R.drawable.ic_palette, PURPLE),
        s("mihome", "Mi Home", R.drawable.ic_home, ORANGE),
        s("remote", "Mi Remote", R.drawable.ic_remote, BLUE),
        s("screenrec", "Quay màn hình", R.drawable.ic_screenrec, RED),
        s("fitness", "Mi Fitness", R.drawable.ic_heart, GREEN),
        s("phone", "Điện thoại", R.drawable.ic_phone, GREEN),
        s("messages", "Tin nhắn", R.drawable.ic_message, BLUE),
        s("contacts", "Danh bạ", R.drawable.ic_person, TEAL),
        s("browser", "Trình duyệt", R.drawable.ic_globe, BLUE),
        s("music", "Nhạc", R.drawable.ic_music, PINK),
        s("battery", "Pin", R.drawable.ic_bolt, GREEN),
        s("datausage", "Dữ liệu", R.drawable.ic_data, BLUE),
        s("wifi", "Wi‑Fi", R.drawable.ic_wifi, BLUE),
        s("bluetooth", "Bluetooth", R.drawable.ic_bluetooth, INDIGO),
        s("hotspot", "Điểm phát", R.drawable.ic_hotspot, TEAL),
        s("display", "Màn hình", R.drawable.ic_brightness, YELLOW),
        s("store", "GetApps", R.drawable.ic_store, ORANGE),
        s("zalo", "Zalo", R.drawable.ic_message, BLUE, "com.zing.zalo"),
        s("messenger", "Messenger", R.drawable.ic_message, PURPLE, "com.facebook.orca"),
        s("facebook", "Facebook", R.drawable.ic_person, BLUE, "com.facebook.katana"),
        s("youtube", "YouTube", R.drawable.ic_play, RED, "com.google.android.youtube"),
        s("tiktok", "TikTok", R.drawable.ic_music, GREY, "com.ss.android.ugc.trill"),
        s("maps", "Bản đồ", R.drawable.ic_place, GREEN, "com.google.android.apps.maps"),
        s("shopee", "Shopee", R.drawable.ic_store, ORANGE, "com.shopee.vn"),
        s("momo", "MoMo", R.drawable.ic_bolt, PINK, "com.mservice.momotransfer"),
        s("grab", "Grab", R.drawable.ic_nav, GREEN, "com.grabtaxi.passenger"),
        s("torch", "Đèn pin", R.drawable.ic_flashlight, YELLOW),
    )

    val DEFAULT = listOf("cleaner", "scanner", "notes", "recorder", "calculator", "camera", "gallery", "settings")

    fun byKey(k: String) = CATALOG.firstOrNull { it.key == k }

    fun selected(ctx: Context): List<Shortcut> {
        val raw = Prefs.store(ctx, "data").getString("shortcuts", null)
        val keys = raw?.split(",")?.filter { it.isNotBlank() } ?: DEFAULT
        return keys.mapNotNull { byKey(it) }.take(8)
    }

    fun setSelected(ctx: Context, keys: List<String>) = Prefs.store(ctx, "data").edit().putString("shortcuts", keys.take(8).joinToString(",")).apply()

    private fun pkg(ctx: Context, p: String): Intent? = ctx.packageManager.getLaunchIntentForPackage(p)
    private fun comp(p: String, c: String) = Intent().setComponent(ComponentName(p, c))
    private fun sel(cat: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, cat)

    /** Intents to try, best first. */
    fun candidates(ctx: Context, key: String): List<Intent?> = when (key) {
        "cleaner" -> listOf(
            Intent("miui.intent.action.GARBAGE_CLEANUP"),
            comp("com.miui.cleanmaster", "com.miui.optimizecenter.MainActivity"), pkg(ctx, "com.miui.cleanmaster"),
            comp("com.miui.securitycenter", "com.miui.optimizecenter.MainActivity"), pkg(ctx, "com.miui.securitycenter"),
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        )
        "security" -> listOf(pkg(ctx, "com.miui.securitycenter"), Intent(Settings.ACTION_SECURITY_SETTINGS))
        "scanner" -> listOf(pkg(ctx, "com.xiaomi.scanner"), pkg(ctx, "com.google.ar.lens"), Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        "notes" -> listOf(pkg(ctx, "com.miui.notes"), pkg(ctx, "com.google.android.keep"), Intent(ctx, MainActivity::class.java).setData(Uri.parse("hyper://app/notes")))
        "recorder" -> listOf(pkg(ctx, "com.android.soundrecorder"), pkg(ctx, "com.miui.soundrecorder"), Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION))
        "calculator" -> listOf(pkg(ctx, "com.miui.calculator"), sel(Intent.CATEGORY_APP_CALCULATOR), pkg(ctx, "com.google.android.calculator"))
        "camera" -> listOf(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), pkg(ctx, "com.android.camera"))
        "gallery" -> listOf(pkg(ctx, "com.miui.gallery"), sel(Intent.CATEGORY_APP_GALLERY), pkg(ctx, "com.google.android.apps.photos"))
        "files" -> listOf(pkg(ctx, "com.mi.android.globalFileexplorer"), pkg(ctx, "com.android.fileexplorer"), pkg(ctx, "com.google.android.apps.nbu.files"), Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        "settings" -> listOf(Intent(Settings.ACTION_SETTINGS))
        "alarm" -> listOf(Intent(AlarmClock.ACTION_SHOW_ALARMS), pkg(ctx, "com.android.deskclock"))
        "timer" -> listOf(Intent(AlarmClock.ACTION_SHOW_TIMERS), pkg(ctx, "com.android.deskclock"))
        "calendar" -> listOf(sel(Intent.CATEGORY_APP_CALENDAR), pkg(ctx, "com.android.calendar"), pkg(ctx, "com.xiaomi.calendar"))
        "weather" -> listOf(pkg(ctx, "com.miui.weather2"), Intent(ctx, MainActivity::class.java).setData(Uri.parse("hyper://app/weather")))
        "compass" -> listOf(pkg(ctx, "com.miui.compass"))
        "themes" -> listOf(pkg(ctx, "com.android.thememanager"), Intent(Settings.ACTION_DISPLAY_SETTINGS))
        "mihome" -> listOf(pkg(ctx, "com.xiaomi.smarthome"))
        "remote" -> listOf(pkg(ctx, "com.duokan.phone.remotecontroller"), pkg(ctx, "com.xiaomi.mitv.phone.remotecontroller"))
        "screenrec" -> listOf(pkg(ctx, "com.miui.screenrecorder"))
        "fitness" -> listOf(pkg(ctx, "com.mi.health"), pkg(ctx, "com.xiaomi.wearable"), pkg(ctx, "com.xiaomi.hm.health"))
        "phone" -> listOf(Intent(Intent.ACTION_DIAL))
        "messages" -> listOf(sel(Intent.CATEGORY_APP_MESSAGING), pkg(ctx, "com.google.android.apps.messaging"), pkg(ctx, "com.android.mms"))
        "contacts" -> listOf(sel(Intent.CATEGORY_APP_CONTACTS), pkg(ctx, "com.android.contacts"))
        "browser" -> listOf(sel(Intent.CATEGORY_APP_BROWSER))
        "music" -> listOf(sel(Intent.CATEGORY_APP_MUSIC), pkg(ctx, "com.miui.player"))
        "battery" -> listOf(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        "datausage" -> listOf(Intent(Settings.ACTION_DATA_USAGE_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        "wifi" -> listOf(Intent(Settings.Panel.ACTION_WIFI), Intent(Settings.ACTION_WIFI_SETTINGS))
        "bluetooth" -> listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        "hotspot" -> listOf(Intent("android.settings.TETHER_SETTINGS"), comp("com.android.settings", "com.android.settings.TetherSettings"), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        "internet" -> listOf(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_DATA_ROAMING_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        "volume" -> listOf(Intent(Settings.Panel.ACTION_VOLUME), Intent(Settings.ACTION_SOUND_SETTINGS))
        "nfc" -> listOf(Intent(Settings.Panel.ACTION_NFC), Intent(Settings.ACTION_NFC_SETTINGS))
        "display" -> listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        "store" -> listOf(pkg(ctx, "com.xiaomi.mipicks"), pkg(ctx, "com.android.vending"))
        "usage" -> listOf(
            comp("com.miui.securitycenter", "com.miui.usagestats.UsageStatsMainActivity"),
            pkg(ctx, "com.google.android.apps.wellbeing"),
            Intent(ctx, MainActivity::class.java).setData(Uri.parse("hyper://app/settings")),
        )
        "dnd_settings" -> listOf(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        "write_settings" -> listOf(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        "notif_access" -> listOf(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        "usage_access" -> listOf(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        "search" -> listOf(Intent(Intent.ACTION_WEB_SEARCH), pkg(ctx, "com.google.android.googlequicksearchbox"), sel(Intent.CATEGORY_APP_BROWSER))
        "voice" -> listOf(Intent("android.speech.action.WEB_SEARCH"), Intent(Intent.ACTION_VOICE_COMMAND), Intent(Intent.ACTION_WEB_SEARCH))
        "lens" -> listOf(pkg(ctx, "com.google.ar.lens"), Intent("com.google.android.googlequicksearchbox.GOOGLE_LENS"), pkg(ctx, "com.xiaomi.scanner"), Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        else -> byKey(key)?.appIcon?.let { listOf(pkg(ctx, it)) } ?: emptyList()
    }
}
