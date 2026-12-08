package com.example.pingo.util

import java.util.Calendar
import java.util.Locale

/**
 * ابزارهای کمکی زبان فارسی:
 * - تبدیل اعداد انگلیسی به ارقام فارسی (۰۱۲۳۴۵۶۷۸۹)
 * - تبدیل تاریخ میلادی به تاریخ شمسی (جلالی) با نام ماه‌های فارسی
 */
object PersianUtils {

    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    private val JALALI_MONTHS = arrayOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    /**
     * تبدیل تمامی ارقام لاتین در رشته به ارقام فارسی
     */
    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(PERSIAN_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * قالب‌بندی عدد صحیح به صورت رشته فارسی
     */
    fun formatInt(value: Int): String = toPersianDigits(value.toString())

    /**
     * قالب‌بندی عدد اعشاری با دقت دلخواه به صورت فارسی
     */
    fun formatDecimal(value: Double, decimals: Int = 1): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val formatted = String.format(Locale.US, "%.${decimals}f", value)
        return toPersianDigits(formatted)
    }

    /**
     * قالب‌بندی زمان پاسخ بر حسب میلی‌ثانیه
     */
    fun formatMs(ms: Double?): String {
        if (ms == null || ms.isNaN() || ms < 0) return "—"
        return "${formatDecimal(ms, 1)} میلی‌ثانیه"
    }

    /**
     * قالب‌بندی کوتاه زمان پاسخ
     */
    fun formatMsShort(ms: Double?): String {
        if (ms == null || ms.isNaN() || ms < 0) return "—"
        return "${formatDecimal(ms, 1)} ms"
    }

    /**
     * تبدیل تاریخ میلادی (سال، ماه، روز) به تاریخ شمسی (جلالی)
     * الگوریتم دقیق کازرونی / بورکوفسکی
     */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }

    /**
     * نمایش تاریخ و ساعت کامل شمسی برای ثبت در تاریخچه پینگ
     * نمونه خروجی: ۱۸ آذر ۱۴۰۵ — ۱۴:۲۵
     */
    fun formatJalaliDateTime(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)
        val monthName = JALALI_MONTHS.getOrElse(jm - 1) { "" }
        val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
        return toPersianDigits("$jd $monthName $jy — $timeStr")
    }

    /**
     * نمایش کوتاه تاریخ شمسی برای محور نمودارها
     * نمونه خروجی: ۱۸/۰۹
     */
    fun formatJalaliShortDate(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val (_, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        return toPersianDigits(String.format(Locale.US, "%02d/%02d", jd, jm))
    }

    /**
     * بررسی آیا زمان مشخص‌شده مربوط به امروز است یا خیر
     */
    fun isToday(timestampMillis: Long): Boolean {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        return now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * بررسی آیا زمان مشخص‌شده در ۷ روز گذشته بوده است یا خیر
     */
    fun isWithinLastWeek(timestampMillis: Long): Boolean {
        val sevenDaysMillis = 7L * 24L * 60L * 60L * 1000L
        return System.currentTimeMillis() - timestampMillis <= sevenDaysMillis
    }
}
