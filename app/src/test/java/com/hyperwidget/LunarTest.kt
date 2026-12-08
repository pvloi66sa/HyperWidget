package com.hyperwidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Đối chiếu với lịch âm Việt Nam đã công bố (múi giờ UTC+7). */
class LunarTest {
    private fun assertLunar(d: Int, m: Int, y: Int, ld: Int, lm: Int, leap: Boolean = false) {
        val l = Lunar.convert(d, m, y)
        assertEquals("ngày âm của $d/$m/$y", ld, l.day)
        assertEquals("tháng âm của $d/$m/$y", lm, l.month)
        assertEquals("tháng nhuận của $d/$m/$y", leap, l.leap)
    }

    @Test
    fun tetNguyenDan() {
        listOf(
            Triple(25, 1, 2020), Triple(12, 2, 2021), Triple(1, 2, 2022), Triple(22, 1, 2023),
            Triple(10, 2, 2024), Triple(29, 1, 2025), Triple(17, 2, 2026), Triple(6, 2, 2027),
            Triple(26, 1, 2028), Triple(13, 2, 2029)
        ).forEach { (d, m, y) -> assertLunar(d, m, y, 1, 1) }
    }

    /** Hai năm Tết Việt Nam khác Trung Quốc vì lệch múi giờ: 1985 và 2007. */
    @Test
    fun tetKhacTrungQuoc() {
        assertLunar(21, 1, 1985, 1, 1)
        assertLunar(17, 2, 2007, 1, 1)
    }

    @Test
    fun thangNhuan() {
        assertLunar(23, 5, 2020, 1, 4, leap = true)
        assertLunar(22, 3, 2023, 1, 2, leap = true)
        assertLunar(25, 7, 2025, 1, 6, leap = true)
    }

    @Test
    fun ramVaGiaoThua() {
        assertLunar(17, 9, 2024, 15, 8)
        assertLunar(18, 8, 2024, 15, 7)
        assertLunar(9, 2, 2024, 30, 12)
    }

    @Test
    fun tenNam() {
        assertEquals("Giáp Thìn", Lunar.yearName(2024))
        assertEquals("Ất Tỵ", Lunar.yearName(2025))
        assertEquals("Bính Ngọ", Lunar.yearName(2026))
    }
}

class HolidaysTest {
    @Test
    fun leAmLich() {
        assertEquals("Tết Nguyên Đán", Holidays.of(10, 2, 2024))
        assertEquals("Tết Trung Thu", Holidays.of(17, 9, 2024))
        assertEquals("Vu Lan", Holidays.of(18, 8, 2024))
        assertEquals("Giỗ Tổ Hùng Vương", Holidays.of(18, 4, 2024))
    }

    @Test
    fun giaoThua() {
        assertEquals("Giao thừa", Holidays.of(9, 2, 2024))
        // 28 tháng Chạp không phải Giao thừa.
        assertTrue(Holidays.of(7, 2, 2024) != "Giao thừa")
    }

    @Test
    fun leDuongLich() {
        assertEquals("Quốc khánh", Holidays.of(2, 9, 2025))
        assertEquals("Giải phóng miền Nam", Holidays.of(30, 4, 2025))
        assertNull(Holidays.of(3, 9, 2025))
    }

    @Test
    fun thangNhuanKhongTinhLe() {
        // 15/4 nhuận năm 2020 (6/6/2020) không phải Phật Đản.
        val l = Lunar.convert(6, 6, 2020)
        assertTrue(l.leap)
        assertFalse(Holidays.of(6, 6, 2020) == "Phật Đản")
    }
}
