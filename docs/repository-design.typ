#import "common.typ": soft

Для чтения и сохранения данных используются репозитории. Остальные части программы обращаются к ним, а не к таблицам базы напрямую. В таблице @data-repositories показано, с какими объектами работает каждый репозиторий и какой класс выполняет запросы Room.

#figure(kind: table, caption: [Репозитории и их реализации], table(
  columns: (1.7fr, 2.3fr, 2fr), align: left,
  table.header([Репозиторий], [Сведения и список объектов], [Реализация Room]),
  [#soft("ReaderRepository")], [Читатели\ readers:\ #soft("Flow<List<Reader>>")], [#soft("RoomReaderRepository")],
  [#soft("LibrarianRepository")], [Библиотекари\ librarians:\ #soft("Flow<List<Librarian>>")], [#soft("RoomLibrarianRepository")],
  [#soft("BranchRepository")], [Филиалы\ branches:\ #soft("Flow<List<LibraryBranch>>")], [#soft("RoomBranchRepository")],
  [#soft("PublicationRepository")], [Издания\ publications:\ #soft("Flow<List<Publication>>")], [#soft("RoomPublicationRepository")],
  [#soft("LoanRepository")], [Выдачи\ loans:\ #soft("Flow<List<Loan>>")], [#soft("RoomLoanRepository")],
)) <data-repositories>

Тип Flow\<List\<T\>\> передаёт не только список, но и его последующие изменения. Здесь T обозначает соответствующий тип объекта из таблицы. У каждой реализации Room есть поле dao: LibraryDao. При чтении она преобразует записи таблиц в объекты программы, при сохранении — обратно.

Методы репозиториев и их назначение приведены в таблице @data-repository-methods. В общих сигнатурах T обозначает тип объекта: Reader, Librarian, LibraryBranch, Publication или Loan. Методы работы с данными объявлены с suspend, чтобы ожидание операции не блокировало поток.

#figure(kind: table, caption: [Методы репозиториев], table(
  columns: (2.4fr, 1.4fr, 2.2fr), align: left,
  table.header([Метод], [Где используется], [Действие и результат]),
  [#soft("findById(id: String): T?")], [Все пять репозиториев], [Найти объект по идентификатору; вернуть null, если записи нет],
  [#soft("save(object: T): Unit")], [Читатели, сотрудники, филиалы, издания], [Сохранить соответствующий объект],
  [#soft("delete(id: String): Unit")], [Читатели и издания], [Удалить запись, если она не связана с выдачами],
  [#soft("readersOnce(): List<Reader>; publicationsOnce(): List<Publication>")], [Читатели и издания], [Прочитать список один раз, без наблюдения за изменениями],
  [#soft("editPublication(publication: Publication): Unit")], [Издания], [Сохранить исправленные сведения с проверкой остатка],
  [#soft("issue(loan: Loan): Boolean")], [Выдачи], [Сохранить выдачу; результат показывает, выполнена ли операция],
  [#soft("issue(loan: Loan, maxActiveLoansPerReader: Int): Boolean")], [Выдачи], [Оформить выдачу с проверкой лимита невозвращённых изданий],
  [#soft("returnLoan(id: String, returnedAt: Long): Loan?")], [Выдачи], [Отметить возврат и вернуть обновлённую запись либо null, если выдача не найдена],
  [#soft("activeCountForReader(readerId: String): Int")], [Выдачи], [Подсчитать незавершённые выдачи читателя],
  [#soft("refreshOverdue(now: Long): Int")], [Выдачи], [Обновить просроченные записи; вернуть число изменений],
)) <data-repository-methods>

Для загрузки учебного набора и очистки выделен #soft("LibraryAdministrationRepository"). #soft("LibraryRepositoryBundle") объединяет эти действия с пятью репозиториями, чтобы передавать зависимости одним объектом. Их поля и методы приведены в таблице @data-repository-bundle.

#figure(kind: table, caption: [Управление данными и объединение репозиториев], table(
  columns: (1.65fr, 2.6fr, 1.75fr), align: left,
  table.header([Тип], [Поля или методы], [Назначение]),
  [#soft("LibraryAdministrationRepository")], [#soft("insertDemo(data: DemoData): Boolean; clearAll(): ClearAllResult")], [Добавить связанный учебный набор или очистить базу],
  [#soft("LibraryRepositoryBundle")], [#soft("readers: ReaderRepository; librarians: LibrarianRepository; branches: BranchRepository; publications: PublicationRepository; loans: LoanRepository")], [Предоставить пять репозиториев и действия управления данными],
  [#soft("RoomRepositoryBundle")], [#soft("database: LibraryDatabase; dao: LibraryDao") и пять реализаций репозиториев Room], [Связать репозитории с одной базой и выполнить загрузку или очистку],
  [#soft("RoomRepositoryBundle")], [#soft("insertDemoData(")\ #soft("branch: BranchRecord,")\ #soft("librarian: LibrarianRecord,")\ #soft("readers: List<ReaderRecord>,")\ publications:\ #soft("List<PublicationRecord>,")\ #soft("loan: LoanRecord): Boolean")], [Добавить подготовленные записи; результат показывает, был ли набор сохранён],
)) <data-repository-bundle>

Ошибки удаления и учёта выделены в отдельные типы. *ActiveLoanDeletionException* возникает при попытке удалить запись, связанную с выдачами. *InventoryException* обозначает ошибку учёта экземпляров. Собственных дополнительных полей у этих классов нет.

Объекты программы и записи базы разделены. Например, Reader описывает читателя в программе, ReaderRecord — строку таблицы. Поля классов записей приведены в таблице @data-record-types; собственных методов обслуживания читателей у них нет.

#figure(kind: table, caption: [Классы записей базы данных], table(
  columns: (1.65fr, 4.35fr), align: left,
  table.header([Класс записи], [Поля и их смысл]),
  [#soft("ReaderRecord")], [Пять полей читателя: идентификатор, имя, год рождения, адрес и организация],
  [#soft("LibrarianRecord")], [Четыре поля сотрудника: идентификатор, имя, должность и филиал],
  [#soft("BranchRecord")], [Три поля филиала: идентификатор, название и адрес],
  [#soft("PublicationRecord")], [Общие поля издания; #soft("kind: String") — вид; #soft("isbn: String?") — номер книги; #soft("issueNumber: Int?") — номер выпуска; #soft("coverImage: ByteArray?") — миниатюра обложки],
  [#soft("LoanRecord")], [#soft("id, readerId, publicationId, librarianId: String") — идентификаторы; #soft("issuedAt, dueAt: Long") — выдача и срок; #soft("returnedAt: Long?") — фактический возврат; #soft("status: String") — состояние],
  [#soft("ClearAllCounts")], [Шесть полей Int: loans, publications, readers, librarians, branches и terms. Хранят число записей по группам перед очисткой],
)) <data-record-types>

#soft("LibraryDatabase") представляет базу, #soft("LibraryDatabaseConstructor") создаёт её, а #soft("LibraryDao") содержит операции чтения и записи. Собственных полей у этих типов нет. Методы перечислены в таблице @data-database-methods.

#figure(kind: table, caption: [Методы доступа к базе данных], table(
  columns: (1.5fr, 2.6fr, 1.9fr), align: left,
  table.header([Тип], [Методы], [Назначение]),
  [#soft("LibraryDatabase")], [#soft("libraryDao(): LibraryDao; directoryDao(): DirectoryDao")], [Получить доступ к основному учёту и справочникам],
  [#soft("LibraryDatabaseConstructor")], [#soft("initialize(): LibraryDatabase")], [Создать объект базы],
  [#soft("LibraryDao")], [#soft("observeReaders, observeLibrarians, observeBranches, observePublications, observeLoans")], [Получать изменения списков записей: #soft("Flow<List<Record>>"), где Record — соответствующий класс записи],
  [#soft("LibraryDao")], [Семейства методов get, save и count], [Читать, сохранять и подсчитывать записи],
  [#soft("LibraryDao")], [#soft("issueLoanAtomically, returnLoanAtomically, deleteReaderIfUnused, deletePublicationIfUnused, insertDemoData, clearAllData")], [Выполнять операции над связанными записями в транзакции],
)) <data-database-methods>

Транзакция сохраняет все изменения либо не сохраняет ни одного. Например, нельзя уменьшить свободный остаток и при этом не записать выдачу. То же правило применяется к возврату, защищённому удалению, загрузке примера и полной очистке.
