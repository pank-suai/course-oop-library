package persistence

import androidx.room3.*
import domain.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "catalogue_terms", indices = [Index(value = ["kind", "nameKey"], unique = true)])
data class TermRecord(@PrimaryKey val id: String, val kind: String, val name: String, val nameKey: String)

@Entity(tableName = "publication_terms", primaryKeys = ["publicationId", "termId"],
    foreignKeys = [ForeignKey(entity = PublicationRecord::class, parentColumns = ["id"], childColumns = ["publicationId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TermRecord::class, parentColumns = ["id"], childColumns = ["termId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("termId")])
data class TermLink(val publicationId: String, val termId: String)

@Dao interface DirectoryDao {
    @Query("SELECT * FROM catalogue_terms ORDER BY nameKey") fun terms(): Flow<List<TermRecord>>
    @Query("SELECT * FROM publication_terms") fun links(): Flow<List<TermLink>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(term: TermRecord): Long
    @Query("UPDATE OR IGNORE catalogue_terms SET name=:name, nameKey=:key WHERE id=:id") suspend fun rename(id:String,name:String,key:String): Int
    @Query("DELETE FROM catalogue_terms WHERE id=:id AND NOT EXISTS (SELECT 1 FROM publication_terms WHERE termId=:id)") suspend fun deleteUnused(id:String): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun link(link: TermLink): Long
    @Query("DELETE FROM publication_terms WHERE publicationId=:pub AND termId=:term") suspend fun unlink(pub:String,term:String): Int
}

class CatalogueDirectory(private val dao: DirectoryDao, private val ids: IdGenerator = UuidIdGenerator()) {
    val terms = dao.terms().map { rows -> rows.map { row -> when (TermKind.valueOf(row.kind)) {
        TermKind.GENRE -> Genre(row.id,row.name); TermKind.LANGUAGE -> Language(row.id,row.name)
        TermKind.SERIES -> Series(row.id,row.name); TermKind.SHELF -> Shelf(row.id,row.name)
    } } }
    val links = dao.links()
    private fun clean(text: String) = text.trim().also { require(it.length in 1..100) { "Введите название длиной от 1 до 100 символов" } }
    suspend fun create(kind: TermKind, text: String) {
        val name=clean(text); check(dao.insert(TermRecord(ids.nextId(),kind.name,name,name.lowercase())) != -1L) { "Такая запись уже есть" }
    }
    suspend fun rename(id:String,text:String) { val name=clean(text); check(dao.rename(id,name,name.lowercase())==1) { "Запись недоступна или название уже занято" } }
    suspend fun remove(id:String) { check(dao.deleteUnused(id)==1) { "Сначала отвяжите запись от изданий" } }
    suspend fun assign(pub:String,term:String) { check(dao.link(TermLink(pub,term)) != -1L) { "Связь уже существует" } }
    suspend fun detach(pub:String,term:String) { dao.unlink(pub,term) }
}
