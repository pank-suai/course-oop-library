package ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val inputFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT)
internal actual fun parseLoanDay(text:String): Long? = try {
    java.time.LocalDate.parse(text.trim(), inputFormat).takeIf {it.year in 1900..9999}?.atStartOfDay(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
} catch (_:java.time.DateTimeException) { null }

internal actual fun formatLoanDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
