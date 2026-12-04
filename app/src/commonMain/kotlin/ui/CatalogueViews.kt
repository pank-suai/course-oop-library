package ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.*
import domain.*
import persistence.TermLink

internal data class PublicationFilters(val kind:String="",val stock:String="",val branch:String="",val year:String="",val publisher:String="",val terms:Map<TermKind,String> = emptyMap()) {
    fun matches(p:Publication, links:List<TermLink>) = (kind.isEmpty() || (kind=="Книга" && p is Book) || (kind=="Периодика" && p is Periodical)) &&
        (stock.isEmpty() || (stock=="Есть в наличии")== (p.availableCopies>0)) && (branch.isEmpty() || p.branchId==branch) &&
        (year.isBlank() || p.publicationYear.toString()==year.trim()) && (publisher.isBlank() || p.publisher.contains(publisher.trim(),true)) &&
        terms.values.all { id -> links.any {it.publicationId==p.id && it.termId==id} }
}
@Composable internal fun ListTools(table:Boolean, setTable:(Boolean)->Unit, expanded:Boolean, toggle:()->Unit, active:Boolean, printEnabled: Boolean, onPrint: () -> Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        FilterChip(!table,{setTable(false)},label={Text("Список")}); FilterChip(table,{setTable(true)},label={Text("Таблица")})
        FilterChip(expanded || active,toggle,label={Text("Фильтры")})
        TextButton(onClick = onPrint, enabled = printEnabled) { Text("Печать списка") }
    }
}
@Composable internal fun FilterChoice(label:String,value:String,opts:List<Pair<String,String>>,change:(String)->Unit) {
    ChoiceField(label,opts.firstOrNull {it.first==value}?.second,listOf("" to "Все")+opts,true,change)
}
@Composable internal fun CatalogFilterFields(f:PublicationFilters,set:(PublicationFilters)->Unit,branches:List<LibraryBranch>,terms:List<CatalogueTerm>) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChoice("Вид",f.kind,listOf("Книга" to "Книга","Периодика" to "Периодика")){set(f.copy(kind=it))}
        FilterChoice("Наличие",f.stock,listOf("Есть в наличии" to "Есть в наличии","Нет в наличии" to "Нет в наличии")){set(f.copy(stock=it))}
        FilterChoice("Филиал",f.branch,branches.map {it.id to it.name}){set(f.copy(branch=it))}
        Field("Год издания",f.year,{set(f.copy(year=it))});Field("Издательство",f.publisher,{set(f.copy(publisher=it))})
        TermKind.entries.forEach { k -> FilterChoice(k.label,f.terms[k].orEmpty(),terms.filter {it.kind==k}.map {it.id to it.name}) { id->set(f.copy(terms=if(id.isEmpty()) f.terms-k else f.terms+(k to id))) } }
        SecondaryButton("Сбросить фильтры",f!=PublicationFilters()){set(PublicationFilters())}
    }
}
@Composable internal fun GridLine(values:List<String>,widths:List<Int>,scroll:ScrollState,header:Boolean=false,action:(@Composable ()->Unit)?=null) {
    Column { Row(Modifier.fillMaxWidth().horizontalScroll(scroll).then(if(header) Modifier.background(LibraryDesign.control) else Modifier),verticalAlignment=Alignment.CenterVertically) {
        values.forEachIndexed {i,v-> Text(v,Modifier.width(widths[i].dp).padding(8.dp),style=if(header) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall) }
        if(action!=null) Box(Modifier.width(135.dp).padding(4.dp)){action()}
    }; if(header && scroll.maxValue>0 && scroll.maxValue<Int.MAX_VALUE) HorizontalScrollbar(rememberScrollbarAdapter(scroll),Modifier.fillMaxWidth().height(8.dp)); HorizontalDivider(color=LibraryDesign.divider) }
}
