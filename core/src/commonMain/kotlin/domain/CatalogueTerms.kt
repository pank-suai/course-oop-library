package domain

enum class TermKind(val label: String) { GENRE("Жанр"), LANGUAGE("Язык"), SERIES("Серия"), SHELF("Полка") }

sealed interface CatalogueTerm : LibraryEntity { val name: String; val kind: TermKind }
data class Genre(override val id: String, override val name: String) : CatalogueTerm { override val kind = TermKind.GENRE }
data class Language(override val id: String, override val name: String) : CatalogueTerm { override val kind = TermKind.LANGUAGE }
data class Series(override val id: String, override val name: String) : CatalogueTerm { override val kind = TermKind.SERIES }
data class Shelf(override val id: String, override val name: String) : CatalogueTerm { override val kind = TermKind.SHELF }
