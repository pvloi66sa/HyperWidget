package com.hyperwidget.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.hyperwidget.R
import com.hyperwidget.core.Pi
import com.hyperwidget.data.Notes
import com.hyperwidget.service.Scheduler

enum class Category(val label: String, val icon: Int) {
    STACK("Ngăn xếp", R.drawable.ic_widgets),
    CLOCK("Đồng hồ & Lịch", R.drawable.ic_alarm),
    WEATHER("Thời tiết", R.drawable.ic_sun),
    SYSTEM("Hệ thống", R.drawable.ic_speed),
    TOOLS("Tiện ích", R.drawable.ic_checklist),
    MEDIA("Giải trí & Liên lạc", R.drawable.ic_music),
}

/** Every widget the app offers. Provider class names W1..W6 are kept so existing widgets survive updates. */
enum class Kind(
    val provider: Class<out AppWidgetProvider>,
    val title: String,
    val desc: String,
    val cat: Category,
    val cols: Int,
    val rows: Int,
    val render: (Rc) -> RemoteViews,
    val usesWeather: Boolean = false,
) {
    STACK_SMALL(StackSmallWidget::class.java, "Ngăn xếp 2×2", "Gộp nhiều widget 2×2 vào một ô, chạm cột chấm để chuyển", Category.STACK, 2, 2, { Stacks.render(it, StackSize.SMALL) }),
    STACK_WIDE(StackWideWidget::class.java, "Ngăn xếp 4×2", "Gộp nhiều widget 4×2 vào một ô, chạm cột chấm để chuyển", Category.STACK, 4, 2, { Stacks.render(it, StackSize.WIDE) }),
    STACK_LARGE(StackLargeWidget::class.java, "Ngăn xếp 4×4", "Dự báo 7 ngày và lịch tháng trong một ô", Category.STACK, 4, 4, { Stacks.render(it, StackSize.LARGE) }),

    CLOCK_WEATHER(W1::class.java, "Đồng hồ & Thời tiết", "Giờ lớn, thời tiết và ngày âm lịch", Category.CLOCK, 4, 2, Clocks::clockWeather, true),
    OVERVIEW(W2::class.java, "Tổng quan hôm nay", "Giờ, thời tiết, can chi và sự kiện sắp tới", Category.CLOCK, 4, 2, Clocks::overview, true),
    LUNAR(W3::class.java, "Lịch âm", "Ngày âm, can chi, tiết khí, giờ hoàng đạo", Category.CLOCK, 4, 2, Clocks::lunar),
    LUNAR_MINI(LunarMiniWidget::class.java, "Lịch âm mini", "Ngày âm lớn, pha mặt trăng, năm can chi", Category.CLOCK, 2, 2, Clocks::lunarMini),
    STACK(StackClockWidget::class.java, "Đồng hồ xếp chồng", "Giờ phút cỡ lớn kiểu HyperOS", Category.CLOCK, 2, 2, Clocks::stack, true),
    ANALOG(AnalogClockWidget::class.java, "Đồng hồ kim", "Mặt số tinh tế, kim giây màu cam", Category.CLOCK, 2, 2, Clocks::analog),
    MONTH(W6::class.java, "Lịch tháng", "Lịch âm dương, ngày lễ, chuyển tháng", Category.CLOCK, 4, 4, MonthCal::render),
    MONTH_MINI(MonthMiniWidget::class.java, "Lịch tháng mini", "Lịch tháng gọn 2×2, ngày âm hôm nay", Category.CLOCK, 2, 2, MonthCal::mini),
    DAY(DayWidget::class.java, "Lịch ngày", "Ngày dương lớn, ngày âm và can chi", Category.CLOCK, 2, 2, Clocks::day),
    BLOC(BlocWidget::class.java, "Lịch bloc", "Lịch xé truyền thống, ca dao mỗi ngày", Category.CLOCK, 2, 3, Clocks::bloc),
    VERTICAL(W4::class.java, "Đồng hồ dọc", "Giờ, thời tiết và âm lịch xếp dọc", Category.CLOCK, 2, 4, Clocks::vertical, true),
    STRIP(W5::class.java, "Dải mini", "Một dòng gọn: giờ, ngày, thời tiết", Category.CLOCK, 4, 1, Clocks::strip, true),
    WORLD(WorldClockWidget::class.java, "Giờ thế giới", "Bốn thành phố, chênh lệch múi giờ", Category.CLOCK, 4, 2, Clocks::world),

    WEATHER(WeatherWidget::class.java, "Thời tiết", "Nền trời động, dự báo theo giờ", Category.WEATHER, 4, 2, WeatherW::weather, true),
    WEATHER_SMALL(WeatherSmallWidget::class.java, "Thời tiết nhỏ", "Nhiệt độ và trạng thái hiện tại", Category.WEATHER, 2, 2, WeatherW::small, true),
    FORECAST(ForecastWidget::class.java, "Dự báo 7 ngày", "Theo giờ, theo ngày, biên độ nhiệt", Category.WEATHER, 4, 4, WeatherW::forecast, true),
    AIR(AirWidget::class.java, "Chất lượng không khí", "Chỉ số AQI và bụi mịn PM2.5", Category.WEATHER, 2, 2, WeatherW::air, true),

    BATTERY(BatteryWidget::class.java, "Pin", "Mức pin, trạng thái sạc, nhiệt độ", Category.SYSTEM, 2, 2, SystemW::battery),
    SYSTEM(SystemWidget::class.java, "Hệ thống", "Pin, RAM, bộ nhớ và dọn dẹp nhanh", Category.SYSTEM, 4, 2, SystemW::system),
    TOGGLES(TogglesWidget::class.java, "Công tắc nhanh", "Đèn pin, Wi‑Fi, dữ liệu, âm thanh…", Category.SYSTEM, 4, 2, SystemW::toggles),
    SHORTCUTS(ShortcutsWidget::class.java, "Phím tắt Xiaomi", "8 lối tắt: dọn dẹp, quét mã, ghi âm…", Category.SYSTEM, 4, 2, SystemW::shortcuts),
    SHORTCUTS_MINI(ShortcutsMiniWidget::class.java, "Phím tắt mini", "4 lối tắt trên một hàng", Category.SYSTEM, 4, 1, SystemW::shortcutsMini),
    USAGE(UsageWidget::class.java, "Thời gian sử dụng", "Thời gian màn hình, ứng dụng, dữ liệu", Category.SYSTEM, 4, 2, SystemW::usage),

    NOTE(NoteWidget::class.java, "Ghi chú", "Ghi chú dán màu, sửa ngay trên màn hình", Category.TOOLS, 2, 2, ToolsW::note),
    TODO(TodoWidget::class.java, "Việc cần làm", "Đánh dấu xong chỉ với một chạm", Category.TOOLS, 2, 2, ToolsW::todo),
    COUNTDOWN(CountdownWidget::class.java, "Đếm ngược", "Đếm ngày đến Tết hoặc dịp của bạn", Category.TOOLS, 2, 2, ToolsW::countdown),
    EVENTS(EventsWidget::class.java, "Sự kiện sắp tới", "Ngày lễ âm dương và kỷ niệm riêng", Category.TOOLS, 4, 2, ToolsW::events),
    AGENDA(AgendaWidget::class.java, "Lịch trình", "Sự kiện từ ứng dụng Lịch", Category.TOOLS, 4, 2, ToolsW::agenda),

    MUSIC(MusicWidget::class.java, "Trình phát nhạc", if (com.hyperwidget.BuildConfig.FULL) "Bìa album, điều khiển phát nhạc" else "Phát/tạm dừng, chuyển bài cho mọi ứng dụng nhạc", Category.MEDIA, 4, 2, MediaW::music),
    CONTACTS(ContactsWidget::class.java, "Liên hệ nhanh", "Gọi người thân chỉ một chạm", Category.MEDIA, 4, 1, MediaW::contacts),
    PHOTO(PhotoWidget::class.java, "Khung ảnh", "Ảnh kỷ niệm đổi mỗi ngày", Category.MEDIA, 2, 2, MediaW::photo),
    SEARCH(SearchWidget::class.java, "Thanh tìm kiếm", "Tìm web, giọng nói, Lens", Category.MEDIA, 4, 1, MediaW::search),
    ;

    val defW: Int get() = cols * 86 - 6
    val defH: Int get() = rows * 86 - 6

    companion object {
        fun of(provider: Class<*>) = entries.first { it.provider == provider }
    }
}

object Widgets {
    private const val TAG = "HyperWidget"

    fun ids(ctx: Context, kind: Kind): IntArray = try {
        AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, kind.provider))
    } catch (e: Exception) {
        IntArray(0)
    }

    fun render(ctx: Context, kind: Kind, id: Int): RemoteViews = try {
        val rc = Rc.of(ctx, id, kind)
        renderSized(ctx, kind, id, rc.wDp, rc.hDp)
    } catch (e: Throwable) {
        Log.e(TAG, "render ${kind.name} failed", e)
        RemoteViews(ctx.packageName, R.layout.w_error).also {
            it.setTextViewText(R.id.err_text, "${kind.title}\nChạm để mở HyperWidget")
            it.setOnClickPendingIntent(android.R.id.background, Pi.app(ctx))
        }
    }

    /**
     * Square widgets (2×2, 4×4) are drawn as a centred square even when the launcher's
     * cell area is taller or wider, like HyperOS's own widgets.
     */
    fun renderSized(ctx: Context, kind: Kind, id: Int, wDp: Int, hDp: Int): RemoteViews {
        if (kind.cols != kind.rows || Stacks.isStack(kind) || kotlin.math.abs(wDp - hDp) <= 4) return kind.render(Rc(ctx, id, wDp, hDp))
        val side = minOf(wDp, hDp)
        val host = RemoteViews(ctx.packageName, R.layout.w_square_host)
        host.removeAllViews(R.id.sq_card)
        host.addView(R.id.sq_card, kind.render(Rc(ctx, id, side, side)))
        host.setViewLayoutWidth(R.id.sq_card, side.toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
        host.setViewLayoutHeight(R.id.sq_card, side.toFloat(), android.util.TypedValue.COMPLEX_UNIT_DIP)
        return host
    }

    fun preview(ctx: Context, kind: Kind, wDp: Int = kind.defW, hDp: Int = kind.defH): RemoteViews = kind.render(Rc(ctx, 0, wDp, hDp, preview = true))

    /** Repaint one widget id whatever kind it is (looks up its provider). */
    fun updateId(ctx: Context, id: Int) {
        val cls = try { AppWidgetManager.getInstance(ctx).getAppWidgetInfo(id)?.provider?.className } catch (e: Exception) { null } ?: return
        Kind.entries.firstOrNull { it.provider.name == cls }?.let { update(ctx, it, intArrayOf(id)) }
    }

    fun update(ctx: Context, kind: Kind, ids: IntArray = ids(ctx, kind), withStacks: Boolean = true) {
        // a stack showing this kind as a card must repaint too
        if (withStacks && !Stacks.isStack(kind) && Stacks.contains(ctx, kind)) {
            update(ctx, Kind.STACK_SMALL, withStacks = false)
            update(ctx, Kind.STACK_WIDE, withStacks = false)
            update(ctx, Kind.STACK_LARGE, withStacks = false)
        }
        if (ids.isEmpty()) return
        val mgr = AppWidgetManager.getInstance(ctx)
        for (id in ids) try {
            mgr.updateAppWidget(id, render(ctx, kind, id))
        } catch (e: Throwable) {
            Log.e(TAG, "update ${kind.name} failed", e)
        }
    }

    fun update(ctx: Context, vararg kinds: Kind) = kinds.forEach { update(ctx, it) }

    fun updateAll(ctx: Context) = Kind.entries.forEach { update(ctx, it, withStacks = false) }

    fun updateWeather(ctx: Context) = Kind.entries.filter { it.usesWeather }.forEach { update(ctx, it) }

    fun installed(ctx: Context): List<Kind> = Kind.entries.filter { ids(ctx, it).isNotEmpty() }

    fun pinSupported(ctx: Context) = AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported

    fun pin(ctx: Context, kind: Kind): Boolean = try {
        AppWidgetManager.getInstance(ctx).requestPinAppWidget(ComponentName(ctx, kind.provider), null, null)
    } catch (e: Exception) {
        false
    }
}

const val MIUI_UPDATE = "miui.appwidget.action.APPWIDGET_UPDATE"

abstract class BaseWidget : AppWidgetProvider() {
    private val kind: Kind by lazy { Kind.of(javaClass) }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        Widgets.update(ctx, kind, ids)
        Scheduler.ensure(ctx)
        if (kind.usesWeather) Scheduler.weatherIfStale(ctx)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle) {
        Widgets.update(ctx, kind, intArrayOf(id))
    }

    override fun onEnabled(ctx: Context) {
        Scheduler.ensure(ctx)
    }

    override fun onReceive(ctx: Context, intent: android.content.Intent) {
        // HyperOS "exposure refresh": the launcher asks Xiaomi-style widgets to repaint when shown.
        if (intent.action == MIUI_UPDATE) {
            val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: Widgets.ids(ctx, kind)
            onUpdate(ctx, AppWidgetManager.getInstance(ctx), ids)
            return
        }
        super.onReceive(ctx, intent)
    }

    override fun onDeleted(ctx: Context, ids: IntArray) {
        if (kind == Kind.NOTE) ids.forEach { Notes.unbind(ctx, it) }
        if (kind == Kind.COUNTDOWN) ids.forEach { com.hyperwidget.data.Events.clearWidgetTarget(ctx, it) }
    }
}

// Legacy provider names (keep!) and new ones. Each is tiny; behaviour lives in Kind.
class W1 : BaseWidget()
class W2 : BaseWidget()
class W3 : BaseWidget()
class W4 : BaseWidget()
class W5 : BaseWidget()
class W6 : BaseWidget()
class StackClockWidget : BaseWidget()
class AnalogClockWidget : BaseWidget()
class BlocWidget : BaseWidget()
class MonthMiniWidget : BaseWidget()
class DayWidget : BaseWidget()
class LunarMiniWidget : BaseWidget()
class StackSmallWidget : BaseWidget()
class StackWideWidget : BaseWidget()
class StackLargeWidget : BaseWidget()
class WorldClockWidget : BaseWidget()
class WeatherWidget : BaseWidget()
class WeatherSmallWidget : BaseWidget()
class ForecastWidget : BaseWidget()
class AirWidget : BaseWidget()
class BatteryWidget : BaseWidget()
class SystemWidget : BaseWidget()
class TogglesWidget : BaseWidget()
class ShortcutsWidget : BaseWidget()
class ShortcutsMiniWidget : BaseWidget()
class UsageWidget : BaseWidget()
class NoteWidget : BaseWidget()
class TodoWidget : BaseWidget()
class CountdownWidget : BaseWidget()
class EventsWidget : BaseWidget()
class AgendaWidget : BaseWidget()
class MusicWidget : BaseWidget()
class ContactsWidget : BaseWidget()
class PhotoWidget : BaseWidget()
class SearchWidget : BaseWidget()
