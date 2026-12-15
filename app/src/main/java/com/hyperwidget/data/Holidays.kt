package com.hyperwidget.data

import java.util.Calendar

/** A dated occurrence of a holiday or personal event. */
data class Occurrence(
    val title: String,
    val epochDay: Long,
    val lunar: Boolean,
    val major: Boolean,
    val emoji: String,
    val eventId: String? = null,
)

object Holidays {
    private data class H(val d: Int, val m: Int, val title: String, val emoji: String, val major: Boolean = false)

    private val SOLAR = listOf(
        H(1, 1, "Tết Dương lịch", "🎉", true),
        H(14, 2, "Lễ Tình nhân", "💝"),
        H(27, 2, "Ngày Thầy thuốc Việt Nam", "🩺"),
        H(8, 3, "Quốc tế Phụ nữ", "🌷", true),
        H(26, 3, "Thành lập Đoàn TNCS", "🎖️"),
        H(30, 4, "Giải phóng miền Nam", "🇻🇳", true),
        H(1, 5, "Quốc tế Lao động", "🛠️", true),
        H(1, 6, "Quốc tế Thiếu nhi", "🎈", true),
        H(28, 6, "Ngày Gia đình Việt Nam", "🏡"),
        H(27, 7, "Ngày Thương binh Liệt sĩ", "🕯️"),
        H(2, 9, "Quốc khánh", "🇻🇳", true),
        H(20, 10, "Phụ nữ Việt Nam", "💐", true),
        H(31, 10, "Halloween", "🎃"),
        H(20, 11, "Nhà giáo Việt Nam", "📚", true),
        H(22, 12, "Quân đội Nhân dân", "🎖️"),
        H(24, 12, "Đêm Giáng sinh", "🎄", true),
        H(25, 12, "Giáng sinh", "🎄", true),
    )
    private val LUNAR = listOf(
        H(1, 1, "Tết Nguyên Đán", "🧧", true),
        H(15, 1, "Tết Nguyên Tiêu", "🏮", true),
        H(3, 3, "Tết Hàn thực", "🍡"),
        H(10, 3, "Giỗ Tổ Hùng Vương", "🇻🇳", true),
        H(15, 4, "Lễ Phật Đản", "🪷"),
        H(5, 5, "Tết Đoan ngọ", "🍑", true),
        H(15, 7, "Lễ Vu Lan", "🌹", true),
        H(15, 8, "Tết Trung thu", "🥮", true),
        H(9, 9, "Tết Trùng Cửu", "🌼"),
        H(10, 10, "Tết Thường tân", "🌾"),
        H(23, 12, "Ông Công Ông Táo", "🐟", true),
    )

    fun epochDay(d: Int, m: Int, y: Int): Long = (Lunar.jd(d, m, y) - 2440588).toLong()

    fun calOf(epochDay: Long): Calendar = Calendar.getInstance().apply {
        val a = Lunar.jdToDate((epochDay + 2440588).toInt())
        clear()
        set(a[2], a[1] - 1, a[0])
    }

    fun todayEpoch(now: Calendar = Calendar.getInstance()): Long =
        epochDay(now.get(Calendar.DAY_OF_MONTH), now.get(Calendar.MONTH) + 1, now.get(Calendar.YEAR))

    /** Holidays falling on a given solar date (used for calendar markers). */
    fun on(d: Int, m: Int, y: Int, l: LunarDate? = null): List<String> {
        val out = ArrayList<String>()
        SOLAR.filter { it.d == d && it.m == m }.forEach { out += it.title }
        val ld = l ?: Lunar.convert(d, m, y)
        if (!ld.leap) LUNAR.filter { it.d == ld.day && it.m == ld.month }.forEach { out += it.title }
        // Giao thừa: last day of lunar month 12
        if (!ld.leap && ld.month == 12 && ld.day >= 29 && Lunar.monthLength(ld) == ld.day) out += "Giao thừa"
        return out
    }

    fun isMajor(d: Int, m: Int, y: Int, l: LunarDate): Boolean =
        SOLAR.any { it.major && it.d == d && it.m == m } ||
            (!l.leap && LUNAR.any { it.major && it.d == l.day && it.m == l.month }) ||
            (!l.leap && l.month == 1 && l.day <= 3)

    /** Upcoming holidays from today (inclusive), sorted. */
    fun upcoming(fromEpoch: Long, withinDays: Int = 400, majorOnly: Boolean = false): List<Occurrence> {
        val from = calOf(fromEpoch)
        val y = from.get(Calendar.YEAR)
        val out = ArrayList<Occurrence>()
        for (yy in y..y + 1) {
            for (h in SOLAR) if (!majorOnly || h.major) out += Occurrence(h.title, epochDay(h.d, h.m, yy), false, h.major, h.emoji)
            for (h in LUNAR) if (!majorOnly || h.major) {
                // the lunar year that overlaps solar year yy
                for (ly in yy - 1..yy) {
                    val s = Lunar.toSolar(h.d, h.m, ly) ?: continue
                    if (s[2] == yy) out += Occurrence(h.title, epochDay(s[0], s[1], s[2]), true, h.major, h.emoji)
                }
            }
            // Giao thừa
            for (ly in yy - 1..yy) {
                val tet = Lunar.toSolar(1, 1, ly + 1) ?: continue
                val e = epochDay(tet[0], tet[1], tet[2]) - 1
                val c = calOf(e)
                if (c.get(Calendar.YEAR) == yy) out += Occurrence("Giao thừa", e, true, true, "🎆")
            }
        }
        return out.filter { it.epochDay >= fromEpoch && it.epochDay <= fromEpoch + withinDays }
            .distinctBy { it.title + it.epochDay }
            .sortedBy { it.epochDay }
    }

    fun nextTet(fromEpoch: Long): Occurrence {
        val y = calOf(fromEpoch).get(Calendar.YEAR)
        for (ly in y - 1..y + 1) {
            val s = Lunar.toSolar(1, 1, ly) ?: continue
            val e = epochDay(s[0], s[1], s[2])
            if (e >= fromEpoch) return Occurrence("Tết ${Lunar.yearCanChi(ly)}", e, true, true, "🧧")
        }
        return Occurrence("Tết Nguyên Đán", fromEpoch, true, true, "🧧")
    }
}
