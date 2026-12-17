package com.hyperwidget.data

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class LunarDate(val day: Int, val month: Int, val year: Int, val leap: Boolean, val jd: Int)

/**
 * Vietnamese lunar calendar (Hồ Ngọc Đức's algorithm, UTC+7), plus can chi,
 * giờ hoàng đạo and the 24 solar terms (tiết khí).
 */
object Lunar {
    private const val TZ = 7.0
    val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")
    val CON_GIAP = arrayOf("Chuột", "Trâu", "Hổ", "Mèo", "Rồng", "Rắn", "Ngựa", "Dê", "Khỉ", "Gà", "Chó", "Lợn")
    private val TIET_KHI = arrayOf(
        "Xuân phân", "Thanh minh", "Cốc vũ", "Lập hạ", "Tiểu mãn", "Mang chủng",
        "Hạ chí", "Tiểu thử", "Đại thử", "Lập thu", "Xử thử", "Bạch lộ",
        "Thu phân", "Hàn lộ", "Sương giáng", "Lập đông", "Tiểu tuyết", "Đại tuyết",
        "Đông chí", "Tiểu hàn", "Đại hàn", "Lập xuân", "Vũ thủy", "Kinh trập",
    )
    private val GIO_HD = arrayOf("110100101100", "001101001011", "110011010010", "101100110100", "001011001101", "010010110011")
    val MONTH_NAMES = arrayOf("Giêng", "Hai", "Ba", "Tư", "Năm", "Sáu", "Bảy", "Tám", "Chín", "Mười", "Mười Một", "Chạp")

    private fun fl(x: Double): Int = floor(x).toInt()

    fun jd(d: Int, m: Int, y: Int): Int {
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045
    }

    /** Julian day number -> [day, month, year] (Gregorian). */
    fun jdToDate(jd: Int): IntArray {
        val a = jd + 32044
        val b = (4 * a + 3) / 146097
        val c = a - (b * 146097) / 4
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = b * 100 + d - 4800 + m / 10
        return intArrayOf(day, month, year)
    }

    private fun newMoon(k: Int): Int {
        val kd = k.toDouble()
        val t = kd / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val r = PI / 180
        var j = 2415020.75933 + 29.53058868 * kd + 0.0001178 * t2 - 0.000000155 * t3
        j += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * r)
        val m = 359.2242 + 29.10535608 * kd - 0.0000333 * t2 - 0.00000347 * t3
        val mp = 306.0253 + 385.81691806 * kd + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * kd - 0.0016528 * t2 - 0.00000239 * t3
        val c = (0.1734 - 0.000393 * t) * sin(m * r) + 0.0021 * sin(2 * r * m) -
            0.4068 * sin(mp * r) + 0.0161 * sin(r * 2 * mp) - 0.0004 * sin(r * 3 * mp) +
            0.0104 * sin(r * 2 * f) - 0.0051 * sin(r * (m + mp)) - 0.0074 * sin(r * (m - mp)) +
            0.0004 * sin(r * (2 * f + m)) - 0.0004 * sin(r * (2 * f - m)) -
            0.0006 * sin(r * (2 * f + mp)) + 0.0010 * sin(r * (2 * f - mp)) +
            0.0005 * sin(r * (2 * mp + m))
        val dt = if (t < -11) 0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        else -0.000278 + 0.000265 * t + 0.000262 * t2
        return fl(j + c - dt + 0.5 + TZ / 24)
    }

    /** Sun longitude in radians [0, 2π) at local midnight starting day [jdn]. */
    private fun sunLongRad(jdn: Int): Double {
        val t = (jdn - 2451545.5 - TZ / 24) / 36525
        val t2 = t * t
        val r = PI / 180
        val m = 357.5291 + 35999.0503 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val dl = (1.9146 - 0.004817 * t - 0.000014 * t2) * sin(r * m) +
            (0.019993 - 0.000101 * t) * sin(r * 2 * m) + 0.00029 * sin(r * 3 * m)
        var l = (280.46645 + 36000.76983 * t + 0.0003032 * t2 + dl) * r
        l -= PI * 2 * floor(l / (PI * 2))
        return l
    }

    private fun sunLong(jdn: Int): Int = fl(sunLongRad(jdn) / PI * 6)

    private fun month11(y: Int): Int {
        val off = jd(31, 12, y) - 2415021
        val k = fl(off / 29.530588853)
        var nm = newMoon(k)
        if (sunLong(nm) >= 9) nm = newMoon(k - 1)
        return nm
    }

    private fun leapOffset(a11: Int): Int {
        val k = fl((a11 - 2415021.076998695) / 29.530588853 + 0.5)
        var i = 1
        var arc = sunLong(newMoon(k + i))
        var last: Int
        do {
            last = arc
            i++
            arc = sunLong(newMoon(k + i))
        } while (arc != last && i < 14)
        return i - 1
    }

    fun convert(d: Int, m: Int, y: Int): LunarDate {
        val dn = jd(d, m, y)
        val k = fl((dn - 2415021.076998695) / 29.530588853)
        var monthStart = newMoon(k + 1)
        if (monthStart > dn) monthStart = newMoon(k)
        var a11 = month11(y)
        var b11 = a11
        var ly: Int
        if (a11 >= monthStart) {
            ly = y
            a11 = month11(y - 1)
        } else {
            ly = y + 1
            b11 = month11(y + 1)
        }
        val ld = dn - monthStart + 1
        val diff = (monthStart - a11) / 29
        var leap = false
        var lm = diff + 11
        if (b11 - a11 > 365) {
            val lo = leapOffset(a11)
            if (diff >= lo) {
                lm = diff + 10
                if (diff == lo) leap = true
            }
        }
        if (lm > 12) lm -= 12
        if (lm >= 11 && diff < 4) ly -= 1
        return LunarDate(ld, lm, ly, leap, dn)
    }

    fun of(c: Calendar): LunarDate = convert(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))

    /** Lunar -> solar. Returns [day, month, year], or null if the leap month doesn't exist. */
    fun toSolar(lDay: Int, lMonth: Int, lYear: Int, leap: Boolean = false): IntArray? {
        val a11: Int
        val b11: Int
        if (lMonth < 11) {
            a11 = month11(lYear - 1)
            b11 = month11(lYear)
        } else {
            a11 = month11(lYear)
            b11 = month11(lYear + 1)
        }
        val k = fl(0.5 + (a11 - 2415021.076998695) / 29.530588853)
        var off = lMonth - 11
        if (off < 0) off += 12
        if (b11 - a11 > 365) {
            val leapOff = leapOffset(a11)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) leapMonth += 12
            if (leap && lMonth != leapMonth) return null
            if (leap || off >= leapOff) off += 1
        } else if (leap) {
            return null
        }
        val monthStart = newMoon(k + off)
        return jdToDate(monthStart + lDay - 1)
    }

    /** Number of days (29 or 30) in the lunar month containing [l]. */
    fun monthLength(l: LunarDate): Int {
        val d = jdToDate(l.jd - l.day + 1 + 29)
        return if (convert(d[0], d[1], d[2]).day == 1) 29 else 30
    }

    fun dayCanChi(jd: Int) = CAN[(jd + 9) % 10] + " " + CHI[(jd + 1) % 12]
    fun yearCanChi(y: Int) = CAN[(y + 6) % 10] + " " + CHI[(y + 8) % 12]
    fun monthCanChi(m: Int, y: Int) = CAN[(y * 12 + m + 3) % 10] + " " + CHI[(m + 1) % 12]
    fun yearAnimal(y: Int) = CON_GIAP[(y + 8) % 12]

    /** Can chi of the current 2-hour block. */
    fun hourCanChi(jd: Int, hour: Int): String {
        val chi = ((hour + 1) / 2) % 12
        val dayCan = (jd + 9) % 10
        val can = (dayCan % 5 * 2 + chi) % 10
        return CAN[can] + " " + CHI[chi]
    }

    /** Auspicious hours of the day: list of (chi name, "23-1"). */
    fun gioHoangDao(jd: Int): List<Pair<String, String>> {
        val pattern = GIO_HD[((jd + 1) % 12) % 6]
        val out = ArrayList<Pair<String, String>>()
        for (i in 0 until 12) if (pattern[i] == '1') out += CHI[i] to "${(i * 2 + 23) % 24}-${(i * 2 + 1) % 24}"
        return out
    }

    fun isHoangDaoNow(jd: Int, hour: Int): Boolean {
        val chi = ((hour + 1) / 2) % 12
        return GIO_HD[((jd + 1) % 12) % 6][chi] == '1'
    }

    /** Solar term in effect on day [jd]. */
    fun tietKhi(jd: Int): String = TIET_KHI[fl(sunLongRad(jd + 1) / PI * 12) % 24]

    fun monthName(m: Int) = MONTH_NAMES[(m - 1).coerceIn(0, 11)]

    /** "Mùng 7", "Rằm", "28"... the conventional way to say a lunar day. */
    fun dayWord(d: Int) = when {
        d == 15 -> "Rằm"
        d <= 10 -> "Mùng $d"
        else -> d.toString()
    }

    // ------------------------------------------------------------ Lịch vạn niên (day quality)

    /** The 12 day spirits; 6 are hoàng đạo (auspicious), 6 hắc đạo. */
    val THAN = arrayOf("Thanh Long", "Minh Đường", "Thiên Hình", "Chu Tước", "Kim Quỹ", "Kim Đường", "Bạch Hổ", "Ngọc Đường", "Thiên Lao", "Huyền Vũ", "Tư Mệnh", "Câu Trận")
    private val THAN_GOOD = booleanArrayOf(true, true, false, false, true, true, false, true, false, false, true, false)

    /** Day spirit index: Thanh Long falls on Tý in months 1/7, Dần in 2/8 … Tuất in 6/12, then runs through the chi. */
    fun dayThan(l: LunarDate): Int {
        val start = ((l.month - 1) % 6) * 2
        return Math.floorMod((l.jd + 1) % 12 - start, 12)
    }

    fun isHoangDaoDay(l: LunarDate) = THAN_GOOD[dayThan(l)]

    /** 12 trực, counted from the solar-term month (tháng tiết khí) as is traditional. */
    val TRUC = arrayOf("Kiến", "Trừ", "Mãn", "Bình", "Định", "Chấp", "Phá", "Nguy", "Thành", "Thu", "Khai", "Bế")
    private val TRUC_GOOD = arrayOf(
        "Xuất hành, khai trương, nhậm chức", "Cúng tế, chữa bệnh, dọn dẹp nhà cửa", "Cầu tài, cúng tế, khai trương",
        "Sửa sang nhà cửa, làm đường", "Cưới hỏi, ký kết, mua bán", "Tu sửa, trồng cây, mua sắm",
        "Phá dỡ nhà cũ, chữa bệnh", "Cúng bái, lễ chùa", "Khai trương, cưới hỏi, nhập học, xây dựng",
        "Thu hoạch, thu nợ, nhập kho", "Khai trương, cưới hỏi, xuất hành, nhập học", "Đắp đê, lấp hố, xây tường",
    )
    private val TRUC_BAD = arrayOf(
        "Động thổ, đào giếng", "Cưới hỏi, xuất vốn", "Kiện tụng, nhậm chức",
        "Đào đất, việc trọng đại", "Kiện tụng, đi xa", "Chuyển nhà, xuất hành xa",
        "Cưới hỏi, khai trương, ký kết", "Leo cao, đi sông nước, việc mạo hiểm", "Kiện tụng, tranh chấp",
        "Khai trương, an táng", "An táng, động thổ", "Khai trương, nhậm chức, chữa mắt",
    )
    /** 1 = tốt, 0 = bình thường, -1 = xấu */
    private val TRUC_RATE = intArrayOf(0, 1, 1, 0, 1, 0, -1, -1, 1, 0, 1, -1)

    private fun monthChiByTiet(jd: Int): Int {
        val deg = Math.toDegrees(sunLongRad(jd + 1))
        val k = floor(((deg - 315.0) % 360.0 + 360.0) % 360.0 / 30.0).toInt()
        return (2 + k) % 12
    }

    fun truc(jd: Int): Int = Math.floorMod((jd + 1) % 12 - monthChiByTiet(jd), 12)

    data class DayInfo(
        val than: String,
        val hoangDao: Boolean,
        val truc: String,
        val good: String,
        val bad: String,
        val xung: String,
        /** 1 tốt, 0 bình thường, -1 xấu */
        val rating: Int,
    ) {
        val ratingText: String get() = when (rating) { 1 -> "Ngày tốt"; -1 -> "Ngày xấu"; else -> "Ngày bình thường" }
        val label: String get() = (if (hoangDao) "Hoàng đạo" else "Hắc đạo") + " ($than)"
    }

    fun dayInfo(l: LunarDate): DayInfo {
        val t = truc(l.jd)
        val hd = isHoangDaoDay(l)
        val tr = TRUC_RATE[t]
        val rating = when {
            hd && tr >= 0 -> 1
            !hd && tr <= 0 -> if (tr < 0) -1 else 0
            else -> 0
        }
        val dayChi = (l.jd + 1) % 12
        return DayInfo(THAN[dayThan(l)], hd, TRUC[t], TRUC_GOOD[t], TRUC_BAD[t], CHI[(dayChi + 6) % 12], rating)
    }
}
