package ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import domain.*
import persistence.CatalogueDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch

@Composable internal fun DirectoryPane(directory: CatalogueDirectory, publications: List<Publication>, padding: Dp) {
    var message by remember { mutableStateOf<String?>(null) }
    val terms by remember(directory) { directory.terms.catch { message = "Не удалось загрузить справочники" } }.collectAsState(emptyList())
    val links by remember(directory) { directory.links.catch { message = "Не удалось загрузить связи" } }.collectAsState(emptyList())
    var kind by remember { mutableStateOf(TermKind.GENRE) }; var id by remember { mutableStateOf<String?>(null) }
    var pub by remember { mutableStateOf<String?>(null) }; var name by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<CatalogueTerm?>(null) }; var busy by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope(); val options=terms.filter { it.kind==kind }; val term=options.find { it.id==id }; val publication=publications.find { it.id==pub }
    fun submit(block: suspend ()->Unit) { if (busy) return; busy=true; message=null;scope.launch { try { block() } catch (e:CancellationException) {throw e} catch (e:Exception) { message=if(e is IllegalArgumentException || e is IllegalStateException) e.message else "Не удалось сохранить изменения" } finally {busy=false} } }
    Catalogue(padding) {
        item { Text("Справочники", style=MaterialTheme.typography.headlineLarge) }
        item { FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) { TermKind.entries.forEach { k -> FilterChip(kind==k,{kind=k;id=null;name="";message=null},label={Text(k.label)}, enabled=!busy) } } }
        item { Field("Название записи",name,{name=it},enabled=!busy) }
        item { SecondaryButton("Добавить запись", !busy && name.isNotBlank()) { submit { directory.create(kind,name);name="" } } }
        item { ChoiceField("Запись",term?.name,options.map {it.id to it.name},!busy) {id=it;name=options.first { e->e.id==it }.name;message=null} }
        if(term!=null) item { FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Переименовать",!busy && name.isNotBlank() && name.trim()!=term.name) { submit {directory.rename(term.id,name)} }
            SecondaryButton("Удалить запись",!busy) {removing=term}
        } }
        if(term!=null) item { ChoiceField("Издание",publication?.title,publications.map { it.id to it.title },!busy) { pub=it } }
        if(term!=null && publication!=null) item {
            val linked=links.any {it.termId==term.id && it.publicationId==publication.id}
            SecondaryButton(if(linked) "Отвязать" else "Привязать",!busy) {submit {if(linked) directory.detach(publication.id,term.id) else directory.assign(publication.id,term.id)}}
        }
        message?.let { item { Notice(it,error=true) } }
        if(term!=null) { val linkedIds=links.filter {it.termId==term.id}.map {it.publicationId}.toSet(); item {Text("Изданий: ${linkedIds.size}",style=MaterialTheme.typography.titleMedium)};publications.filter {it.id in linkedIds}.forEach { item { Text(it.title) } } }
    }
    removing?.let { target -> ConfirmDialog("Удалить запись?",target.name,"Удалить",{removing=null},{removing=null;submit {directory.remove(target.id);id=null;name=""}}) }
}
