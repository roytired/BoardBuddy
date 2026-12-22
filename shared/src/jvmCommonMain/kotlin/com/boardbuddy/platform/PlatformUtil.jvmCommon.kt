package com.boardbuddy.platform

import kotlinx.datetime.LocalDate
import java.time.LocalDate as JavaLocalDate
import java.time.LocalDateTime as JavaLocalDateTime
import java.time.LocalTime as JavaLocalTime
import java.util.UUID

actual object PlatformUtil {
    actual fun generateUuid(): String = UUID.randomUUID().toString()

    actual fun currentTimeMillis(): Long = System.currentTimeMillis()

    actual fun todayLocalDate(): LocalDate {
        val now = JavaLocalDate.now()
        return LocalDate(now.year, now.monthValue, now.dayOfMonth)
    }

    actual fun currentMinuteOfDay(): Int {
        val now = JavaLocalTime.now()
        return now.hour * 60 + now.minute
    }

    actual fun currentDateAndMinute(): Pair<LocalDate, Int> {
        val now = JavaLocalDateTime.now()
        return LocalDate(now.year, now.monthValue, now.dayOfMonth) to (now.hour * 60 + now.minute)
    }
}
