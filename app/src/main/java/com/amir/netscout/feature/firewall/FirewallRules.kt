package com.amir.netscout.feature.firewall

import java.net.IDN
import java.util.Locale

/** Daily local-time interval. Start is inclusive, end exclusive; equal endpoints are invalid. */
internal data class DailyWindow(val start: Int, val end: Int) {
    init { require(start in 0..1439 && end in 0..1439 && start != end) }
    fun contains(minute: Int) = if (start < end) minute in start until end else minute >= start || minute < end

    companion object {
        fun minute(text: String): Int? {
            if (!text.matches(Regex("[0-9]{2}:[0-9]{2}"))) return null
            val h = text.substring(0, 2).toInt()
            val m = text.substring(3, 5).toInt()
            return if (h < 24 && m < 60) h * 60 + m else null
        }
    }
}

internal data class WeeklyWindows(val byDay: Map<java.time.DayOfWeek, DailyWindow>) {
    fun contains(day: java.time.DayOfWeek, minute: Int): Boolean {
        val today = byDay[day]
        val yesterday = byDay[day.minus(1)]
        return (today != null && if (today.start < today.end) minute in today.start until today.end else minute >= today.start) ||
            (yesterday != null && yesterday.start > yesterday.end && minute < yesterday.end)
    }
}

internal object DomainRules {
    fun normalize(line: String): String? = try {
        val value = IDN.toASCII(line.trim().trimEnd('.'), IDN.USE_STD3_ASCII_RULES).lowercase(Locale.ROOT)
        value.takeIf { it.length <= 253 && it.contains('.') && it.last().isLetter() && it.split('.').all { label -> label.length in 1..63 } }
    } catch (_: IllegalArgumentException) { null }

    fun parse(text: String): Set<String> {
        require(text.length <= 64_000)
        val domains = text.lineSequence().map(String::trim).filter(String::isNotEmpty).map {
            requireNotNull(normalize(it))
        }.toSet()
        require(domains.size <= 2_000)
        return domains
    }

    fun blocks(name: String, rules: Set<String>): Boolean {
        var suffix = normalize(name) ?: return false
        while (suffix.contains('.')) {
            if (suffix in rules) return true
            suffix = suffix.substringAfter('.')
        }
        return false
    }
}
