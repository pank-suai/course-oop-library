package persistence

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.*

class CatalogueDirectoryTest {
    @Test fun migrateV2AndKeepDirectoryLinksAcrossReopen() = runBlocking {
        val dir = Files.createTempDirectory("catalogue-v2-").toFile(); val file=dir.resolve("db.sqlite")
        try {
            BundledSQLiteDriver().open(file.absolutePath).use { conn ->
                val sql=checkNotNull(javaClass.getResource("/catalog-v2.sql")).readText()
                sql.split(';').filter {it.isNotBlank()}.forEach {conn.execSQL(it.trim())}
            }
            val db=buildDatabase(databaseBuilder(file)); val store=RoomRepositoryBundle(db);val directory=CatalogueDirectory(db.directoryDao())
            try {
                assertEquals("Филиал",store.branches.findById("branch")?.name)
                store.publications.save(Book("p","Книга","Автор","Издатель",2022,1,1,"branch",null))
                for(k in TermKind.entries) directory.create(k,"Пример")
                assertFails { directory.create(TermKind.GENRE," ПРИМЕР ") }
                for(t in directory.terms.first()) directory.assign("p",t.id)
                val genre=directory.terms.first().filterIsInstance<Genre>().single();directory.rename(genre.id,"Поэзия")
                assertFails {directory.remove(genre.id)};assertFails {directory.assign("p",genre.id)}
            } finally { db.close() }
            val next=buildDatabase(databaseBuilder(file));try {
                val d=CatalogueDirectory(next.directoryDao());val entries=d.terms.first();assertEquals(TermKind.entries.toSet(),entries.map {it.kind}.toSet());assertEquals(4,d.links.first().size)
                val genre=entries.filterIsInstance<Genre>().single();assertEquals("Поэзия",genre.name);d.detach("p",genre.id);d.remove(genre.id)
                val s=RoomRepositoryBundle(next);s.publications.delete("p");assertTrue(d.links.first().isEmpty());s.clearAll();assertTrue(d.terms.first().isEmpty())
            } finally { next.close() }
        } finally {dir.deleteRecursively()};Unit
    }
}
