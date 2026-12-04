package ui

internal expect fun parseLoanDay(text:String): Long?
internal expect fun formatLoanDate(epochMillis: Long): String
