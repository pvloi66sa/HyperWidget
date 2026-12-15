package com.hyperwidget

import com.hyperwidget.data.Holidays
import com.hyperwidget.data.Lunar
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LunarTest {
    @Test
    fun tetDates() {
        // Known Tết Nguyên Đán (1/1 âm lịch) dates in Vietnam
        val tet = mapOf(2023 to intArrayOf(22, 1), 2024 to intArrayOf(10, 2), 2025 to intArrayOf(29, 1), 2026 to intArrayOf(17, 2), 2027 to intArrayOf(6, 2))
        for ((y, dm) in tet) {
            val l = Lunar.convert(dm[0], dm[1], y)
            assertEquals("day $y", 1, l.day)
            assertEquals("month $y", 1, l.month)
            assertEquals("year $y", y, l.year)
            assertArrayEquals(intArrayOf(dm[0], dm[1], y), Lunar.toSolar(1, 1, y))
        }
    }

    @Test
    fun canChi() {
        assertEquals("Bính Ngọ", Lunar.yearCanChi(2026))
        assertEquals("Đinh Mùi", Lunar.yearCanChi(2027))
        assertEquals("Giáp Thìn", Lunar.yearCanChi(2024))
        // 15/12/2026 is 7/11 Bính Ngọ, day Quý Hợi
        val l = Lunar.convert(15, 12, 2026)
        assertEquals(7, l.day); assertEquals(11, l.month); assertEquals(2026, l.year)
        assertEquals("Quý Hợi", Lunar.dayCanChi(l.jd))
        assertEquals(listOf("Sửu", "Thìn", "Ngọ", "Mùi", "Tuất", "Hợi"), Lunar.gioHoangDao(l.jd).map { it.first })
    }

    @Test
    fun leapMonth2025() {
        // Năm Ất Tỵ 2025 có tháng 6 nhuận, bắt đầu 25/7/2025
        val l = Lunar.convert(25, 7, 2025)
        assertEquals(1, l.day); assertEquals(6, l.month); assertTrue(l.leap)
        assertArrayEquals(intArrayOf(25, 7, 2025), Lunar.toSolar(1, 6, 2025, leap = true))
    }

    @Test
    fun roundTripTenYears() {
        var e = Holidays.epochDay(1, 1, 2020)
        val end = Holidays.epochDay(31, 12, 2030)
        while (e <= end) {
            val c = Holidays.calOf(e)
            val d = c.get(java.util.Calendar.DAY_OF_MONTH)
            val m = c.get(java.util.Calendar.MONTH) + 1
            val y = c.get(java.util.Calendar.YEAR)
            val l = Lunar.convert(d, m, y)
            assertTrue(l.day in 1..30)
            assertArrayEquals("$d/$m/$y", intArrayOf(d, m, y), Lunar.toSolar(l.day, l.month, l.year, l.leap))
            e++
        }
    }

    @Test
    fun holidays() {
        val from = Holidays.epochDay(15, 12, 2026)
        val next = Holidays.upcoming(from, 400)
        assertTrue(next.any { it.title == "Tết Nguyên Đán" && it.epochDay == Holidays.epochDay(6, 2, 2027) })
        assertTrue(next.any { it.title == "Giao thừa" && it.epochDay == Holidays.epochDay(5, 2, 2027) })
        assertEquals(Holidays.epochDay(6, 2, 2027), Holidays.nextTet(from).epochDay)
    }
}
