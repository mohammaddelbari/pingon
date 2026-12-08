package com.example.pingo.util

/**
 * اعتبارسنجی و پاکسازی آدرس میزبان (IPv4، IPv6 و نام دامنه)
 * برای جلوگیری از خطاهای ورودی و تزریق دستور در اجرای ping سیستم
 */
object HostValidator {

    private val IPV4_REGEX = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )

    // الگوی معتبر برای آدرس‌های IPv6 استاندارد و فشرده
    private val IPV6_REGEX = Regex(
        "^(([0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}|" +
            "([0-9a-fA-F]{1,4}:){1,7}:|" +
            "([0-9a-fA-F]{1,4}:){1,6}:[0-9a-fA-F]{1,4}|" +
            "([0-9a-fA-F]{1,4}:){1,5}(:[0-9a-fA-F]{1,4}){1,2}|" +
            "([0-9a-fA-F]{1,4}:){1,4}(:[0-9a-fA-F]{1,4}){1,3}|" +
            "([0-9a-fA-F]{1,4}:){1,3}(:[0-9a-fA-F]{1,4}){1,4}|" +
            "([0-9a-fA-F]{1,4}:){1,2}(:[0-9a-fA-F]{1,4}){1,5}|" +
            "[0-9a-fA-F]{1,4}:((:[0-9a-fA-F]{1,4}){1,6})|" +
            ":((:[0-9a-fA-F]{1,4}){1,7}|:))$"
    )

    // الگوی نام دامنه یا hostname معتبر
    private val DOMAIN_REGEX = Regex(
        "^(?=.{1,253}$)(?!-)[a-zA-Z0-9-]{1,63}(?<!-)(\\.[a-zA-Z0-9-]{1,63}(?<!-))*\\.?$"
    )

    sealed class ValidationResult {
        data class Valid(val sanitizedHost: String, val isIpv6: Boolean) : ValidationResult()
        data object Empty : ValidationResult()
        data object InvalidFormat : ValidationResult()
    }

    /**
     * پاکسازی ورودی کاربر (حذف http/https، مسیرها و فاصله‌ها) و اعتبارسنجی امنیتی
     */
    fun validate(rawInput: String): ValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ValidationResult.Empty

        // حذف پیشوند پروتکل و مسیر در صورت وارد کردن URL کامل
        var cleaned = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .trim()

        // حذف براکت‌های IPv6 در صورت وجود مانند [2001:4860:4860::8888]
        if (cleaned.startsWith("[") && cleaned.endsWith("]")) {
            cleaned = cleaned.substring(1, cleaned.length - 1)
        }

        if (cleaned.isEmpty()) return ValidationResult.Empty

        // مسدود کردن کاراکترهای خطرناک شل برای امنیت اجرای ProcessBuilder
        if (cleaned.any { it.isWhitespace() || it in setOf(';', '&', '|', '$', '`', '(', ')', '<', '>', '\\', '"', '\'') }) {
            return ValidationResult.InvalidFormat
        }

        if (IPV4_REGEX.matches(cleaned)) {
            return ValidationResult.Valid(sanitizedHost = cleaned, isIpv6 = false)
        }
        if (IPV6_REGEX.matches(cleaned)) {
            return ValidationResult.Valid(sanitizedHost = cleaned, isIpv6 = true)
        }
        if (DOMAIN_REGEX.matches(cleaned) && (cleaned.contains('.') || cleaned.equals("localhost", ignoreCase = true))) {
            return ValidationResult.Valid(sanitizedHost = cleaned.lowercase(), isIpv6 = false)
        }
        return ValidationResult.InvalidFormat
    }
}
