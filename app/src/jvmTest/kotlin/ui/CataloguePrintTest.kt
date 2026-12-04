package ui

import java.awt.Color
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Paper
import java.awt.print.Printable
import java.text.MessageFormat
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import java.io.File
import java.time.Instant
import domain.Loan
import domain.LoanState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CataloguePrintTest {
    @Test fun `A4 print layout renders Cyrillic content and paginates long lists`() {
        SwingUtilities.invokeAndWait {
            fun day(date: String) = Instant.parse("${date}T12:00:00Z").toEpochMilli()
            val loan = Loan("demo-loan", "demo-reader", "demo-book", "demo-librarian", day("2024-02-01"), day("2024-02-08"), LoanState.Returned(day("2024-02-06")))
            val document = loansPrint(listOf(LoanRow(loan, "Алексей Петров", "Библиотечное дело")), "Карточка выдачи")
            val pane = printableCatalogue(document)
            val printedText = pane.document.getText(0, pane.document.length)
            for (value in listOf("Библиотечное дело", "Алексей Петров", "01.02.2024", "08.02.2024", "06.02.2024", "Таблица 1")) {
                assertTrue(printedText.contains(value), value)
            }
            assertTrue(pane.font.canDisplayUpTo(printedText) == -1)
            val paper = Paper().apply { setSize(595.28, 841.89); setImageableArea(42.0, 42.0, 511.0, 757.0) }
            val format = PageFormat().apply { setPaper(paper) }
            val page = BufferedImage(1786, 2526, BufferedImage.TYPE_INT_RGB)
            val gg = page.createGraphics()
            try {
                gg.color = Color.WHITE
                gg.fillRect(0, 0, page.width, page.height)
                gg.scale(3.0, 3.0)
                val printable = pane.getPrintable(null, MessageFormat("Страница {0}"))
                assertEquals(Printable.PAGE_EXISTS, printable.print(gg, format, 0))
                assertEquals(Printable.NO_SUCH_PAGE, printable.print(gg, format, 1))
                // A table has a continuous rule across the printable width; running text does not.
                assertTrue((82..260).any { y -> (45..545).count { x -> page.getRGB(x * 3, y * 3) != Color.WHITE.rgb } > 480 }, "Expected a table rule across the page")
                assertTrue((303..330).any { y -> (45..545).count { x -> page.getRGB(x * 3, y * 3) != Color.WHITE.rgb } > 480 }, "Expected the closing rule below the last record")
                val out = File("build/reports/ui-design/printed-loan.png")
                out.parentFile.mkdirs()
                assertTrue(ImageIO.write(page, "png", out))
                val long = printableCatalogue(CataloguePrint("Каталог изданий", List(100) { "Книга ${it + 1}\nАвтор, 2026" }, "Сведения об изданиях", "Издание")).getPrintable(null, null)
                assertEquals(Printable.PAGE_EXISTS, long.print(gg, format, 1))
            } finally { gg.dispose() }
        }
    }
}
