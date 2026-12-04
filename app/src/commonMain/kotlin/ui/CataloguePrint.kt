package ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import domain.Book
import domain.LoanState
import domain.Periodical
import domain.Publication
import domain.Reader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class CataloguePrint(
    val title: String,
    val entries: List<String>,
    val caption: String,
    val recordHeading: String,
    val cardFields: List<Pair<String, String>>? = null,
)

internal expect suspend fun printCatalogueOnDesktop(document: CataloguePrint)

internal val LocalCataloguePrint = staticCompositionLocalOf<suspend (CataloguePrint) -> Unit> {
    ::printCatalogueOnDesktop
}

/** A snapshotted set of visible records; never re-query the entire catalogue on printing. */
@Composable
internal fun rememberCataloguePrinter(): CataloguePrinter {
    val scope = rememberCoroutineScope()
    val print = LocalCataloguePrint.current
    val status = remember { mutableStateOf<String?>(null) }
    val busy = remember { mutableStateOf(false) }
    return CataloguePrinter(busy.value, status.value) { document ->
        if (!busy.value && document.entries.isNotEmpty()) {
            busy.value = true
            status.value = null
            scope.launch {
                try {
                    print(document)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    status.value = "Не удалось открыть печать. Проверьте настройки принтера."
                } finally {
                    busy.value = false
                }
            }
        }
    }
}

internal class CataloguePrinter(val busy: Boolean, val error: String?, val submit: (CataloguePrint) -> Unit)

// The roster deliberately omits addresses and birth years.
internal fun readersPrint(rows: List<Reader>) = CataloguePrint("Читатели", rows.map {
    "${it.fullName}\nОрганизация: ${it.organization}"
}, "Список читателей", "Читатель")

internal fun publicationsPrint(rows: List<Publication>, title: String = "Каталог изданий"): CataloguePrint {
    val fields = rows.map {
        buildList {
            add("Издание" to it.title)
            add((if (it is Periodical) "Редакторы" else "Авторы") to it.authors)
            add("Издательство" to it.publisher)
            add("Год издания" to it.publicationYear.toString())
            when (it) {
                is Book -> { add("Вид" to "Книга"); it.isbn?.takeIf(String::isNotBlank)?.let { isbn -> add("ISBN" to isbn) } }
                is Periodical -> add("Вид" to "Периодика № ${it.issueNumber}")
                else -> add("Вид" to "Издание")
            }
            add("Свободно" to "${it.availableCopies} из ${it.totalCopies}")
        }
    }
    return catalogueWithFields(title, fields, "Сведения об изданиях", "Сведения об издании")
}

internal fun loansPrint(rows: List<LoanRow>, title: String = "Журнал выдач"): CataloguePrint {
    val fields = rows.map { row ->
        val returned = (row.loan.state as? LoanState.Returned)?.let { formatLoanDate(it.returnedAt) } ?: "—"
        val status = when (row.loan.state) {
            LoanState.Active -> "На руках"
            LoanState.Overdue -> "Просрочено"
            is LoanState.Returned -> "Возвращено"
        }
        listOf("Издание" to row.publicationTitle, "Читатель" to row.readerName,
            "Выдано" to formatLoanDate(row.loan.issuedAt), "Вернуть до" to formatLoanDate(row.loan.dueAt),
            "Возвращено" to returned, "Статус" to status)
    }
    return catalogueWithFields(title, fields, "Сведения о выдачах", "Сведения о выдаче")
}

private fun catalogueWithFields(title: String, fields: List<List<Pair<String, String>>>, listCaption: String, cardCaption: String): CataloguePrint {
    val card = if (title.startsWith("Карточка ")) fields.singleOrNull() else null
    val entries = fields.map { row ->
        (listOf(row.first().second) + row.drop(1).map { (label, value) -> "$label: $value" }).joinToString("\n")
    }
    return CataloguePrint(title, entries, if (card == null) listCaption else cardCaption, "Издание", card)
}
