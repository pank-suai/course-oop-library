package ui

import java.awt.Color
import java.awt.Font
import java.text.MessageFormat
import javax.print.attribute.HashPrintRequestAttributeSet
import javax.print.attribute.standard.MediaSizeName
import javax.swing.JTextPane
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext

internal actual suspend fun printCatalogueOnDesktop(document: CataloguePrint) {
    withContext(Dispatchers.Swing) {
        printableCatalogue(document).print(null, MessageFormat("Страница {0}"), true, null,
            HashPrintRequestAttributeSet(MediaSizeName.ISO_A4), true)
    }
}

private fun String.printHtml() = buildString {
    for (ch in this@printHtml) append(when (ch) {
        '&' -> "&amp;"; '<' -> "&lt;"; '>' -> "&gt;"; '"' -> "&quot;"; '\n' -> "<br>"; else -> ch.toString()
    })
}

/** Fixed markup; catalogue values enter only as escaped text. */
internal fun printableCatalogue(document: CataloguePrint) = JTextPane().apply {
    contentType = "text/html"
    background = Color.WHITE
    foreground = Color.BLACK
    font = Font("Times New Roman", Font.PLAIN, 12)
    val fields = document.cardFields
    val headings = if (fields != null) listOf("Показатель", "Значение") else listOf("№", document.recordHeading, "Сведения")
    val widths = if (fields != null) listOf("36%", "64%") else listOf("8%", "36%", "56%")
    val rows = fields?.map { (label, value) -> listOf(label, value) } ?: document.entries.mapIndexed { i, entry ->
        listOf((i + 1).toString(), entry.substringBefore('\n'), entry.substringAfter('\n', "—"))
    }
    text = buildString {
        append("<html><body style='font-family: Times New Roman, serif; font-size: 12pt; color: #000000; margin: 0;'>")
        append("<p align='center' style='font-size: 17pt; margin-top: 0; margin-bottom: 17pt;'><b>${document.title.printHtml()}</b></p>")
        append("<p style='margin-top: 0; margin-bottom: 6pt;'>Таблица 1 — ${document.caption.printHtml()}</p>")
        append("<table width='100%' border='1' bordercolor='#222222' cellspacing='0' cellpadding='6'>")
        append("<tr>")
        headings.forEachIndexed { index, heading ->
            append("<th width='${widths[index]}' bgcolor='#ebebeb' align='center'>${heading.printHtml()}</th>")
        }
        append("</tr>")
        for (row in rows) {
            append("<tr>")
            row.forEachIndexed { index, cell ->
                val alignment = if (fields == null && index == 0) "center" else "left"
                append("<td align='$alignment' valign='top'>${cell.printHtml()}</td>")
            }
            append("</tr>")
        }
        // Leave a line after the table so Swing's printable includes the closing rule.
        append("</table><p style='margin: 0;'>&nbsp;</p></body></html>")
    }
    isEditable = false
}
