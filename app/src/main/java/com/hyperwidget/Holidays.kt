package com.hyperwidget

import java.util.Calendar

/** Ngày lễ, Tết phổ biến ở Việt Nam (dương lịch và âm lịch). */
object Holidays {
    private val SOLAR = mapOf(
        101 to "Tết Dương lịch", 214 to "Lễ Tình nhân", 308 to "Quốc tế Phụ nữ",
        430 to "Giải phóng miền Nam", 501 to "Quốc tế Lao động", 601 to "Quốc tế Thiếu nhi",
        902 to "Quốc khánh", 1020 to "Phụ nữ Việt Nam", 1120 to "Nhà giáo Việt Nam",
        1224 to "Đêm Giáng sinh", 1225 to "Giáng sinh"
    )
    private val LUNAR = mapOf(
        101 to "Tết Nguyên Đán", 102 to "Mùng 2 Tết", 103 to "Mùng 3 Tết", 115 to "Rằm tháng Giêng",
        303 to "Tết Hàn thực", 310 to "Giỗ Tổ Hùng Vương", 415 to "Phật Đản", 505 to "Tết Đoan Ngọ",
        715 to "Vu Lan", 815 to "Tết Trung Thu", 1223 to "Ông Công Ông Táo"
    )

    /** Tên ngày lễ của ngày dương [d]/[m]/[y], hoặc null. Lễ âm lịch được ưu tiên. */
    fun of(d: Int, m: Int, y: Int, l: LunarDate = Lunar.convert(d, m, y)): String? {
        if (!l.leap) {
            LUNAR[l.month * 100 + l.day]?.let { return it }
            // Giao thừa: ngày cuối tháng Chạp (tháng có thể 29 hoặc 30 ngày).
            if (l.month == 12 && l.day >= 29) {
                val c = Calendar.getInstance().apply { set(y, m - 1, d); add(Calendar.DAY_OF_MONTH, 1) }
                val n = Lunar.convert(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))
                if (n.day == 1 && n.month == 1) return "Giao thừa"
            }
        }
        return SOLAR[m * 100 + d]
    }
}
