#import "lib/guap-template.typ": *
#import "../docs/test-data.typ": test-count, core-test-count, app-test-count
#show: presentation.with(
  title: [Разработка настольного приложения \
    для организации взаимодействия объектов \
    библиотечной информационной системы],
  subtitle: [Объектно-ориентированное программирование \
    Панков Василий Дмитриевич, М412 \
    Руководитель: Е. О. Шумова],
  author: ("Панков Василий Дмитриевич",),
  year: 2026,
)

#let figure-img(path, height) = align(center)[#image(path, width: 100%, height: height, fit: "contain")]
#let screen(label, name, height: 2.45in) = align(center)[
  #text(size: 28pt, weight: "bold", fill: guap-dark-blue, label)
  #v(5pt)
  #figure-img("screens/" + name + ".png", height)
]
#let pair(a, b) = grid(columns: (1fr, 1fr), gutter: 20pt, a, b)
#let strip(a, b, c) = grid(columns: (1fr, 1fr, 1fr), gutter: 18pt, a, b, c)
#let entry(name, desc) = block(width: 100%, fill: guap-blue.lighten(94%), radius: 8pt, inset: 12pt)[
  #set par(leading: 0.26em)
  #text(size: 28pt, weight: "bold", fill: guap-dark-blue, name) \
  #desc
]

#let pattern(name, key, height: 2.75in) = align(center)[
  #text(size: 28pt, weight: "bold", fill: guap-dark-blue, name)
  #v(10pt)
  #figure-img("diagrams/slide-pattern-" + key + ".svg", height)
]

#slide(title: "Предметная область")[
  #figure-img("diagrams/shumova-domain.svg", 2.75in)
  #align(center)[Выдача связывает читателя с изданием и сохраняет историю.]
]

#slide(title: "Диаграмма классов: основной учёт")[
  #figure-img("diagrams/shumova-entities.svg", 3.2in)
  #align(center)[Читатель и издание связаны через записи о выдаче.]
]

#slide(title: "Диаграмма классов: справочники")[
  #figure-img("diagrams/shumova-directory.svg", 2.95in)
  #align(center)[Жанр, язык, серия и полка помогают отбирать издания.]
]

#slide(title: "Паттерны проектирования: данные и экран")[
  #pair(
    pattern([Репозиторий], "repository"),
    pattern([MVVM], "mvvm"),
  )
  #align(center)[Доступ к базе и управление экраном разделены.]
]

#slide(title: "Паттерны: правила и создание объектов")[
  #pair(
    pattern([Стратегия], "strategy"),
    pattern([Фабрика], "factory"),
  )
  #align(center)[Стратегия задаёт срок, фабрика создаёт объект.]
]

#slide(title: "Паттерны проектирования: изменения")[
  #pair(
    pattern([Наблюдатель], "observer"),
    pattern([Состояние], "state"),
  )
  #align(center)[Список обновляется при изменении данных.]
]

#slide(title: "Паттерны проектирования: фасад")[
  #figure-img("diagrams/slide-pattern-facade.svg", 3.45in)
  #align(center)[Вызов issueLoan запускает проверку и выдачу.]
]

#slide(title: "Управляющие классы")[
  #figure-img("diagrams/shumova-control.svg", 3.25in)
  #align(center)[Справочники ведёт CatalogueDirectory.]
]

#slide(title: "Разработка интерфейса: основные разделы")[
  #strip(screen([Читатели], "readers-empty"), screen([Издания], "publications-empty"), screen([Выдачи], "loans-empty"))
]

#slide(title: "Разработка интерфейса: служебные разделы")[
  #pair(screen([Справочники], "directory-empty"), screen([Настройки], "settings"))
]

#slide(title: "Разработка интерфейса: регистрация")[
  #strip(screen([Читатель], "reader-form-empty"), screen([Книга], "book-form-empty"), screen([Периодика], "periodical-form-empty"))
]

#slide(title: "Разработка интерфейса: выдача")[
  #pair(
    screen([Новая выдача], "loan-form-empty", height: 3.3in),
    entry([До заполнения], [Читатель и издание не выбраны. По умолчанию стоит сегодняшняя дата. Кнопка выдачи недоступна.]),
  )
]

#slide(title: "Программирование основных методов")[
  #text(weight: "bold", fill: guap-dark-blue)[Алгоритм 1. Выдача]
  + Проверить участников и дату; вычислить срок возврата.
  + В транзакции проверить лимит и уменьшить свободный остаток.
  + Записать выдачу. При отказе остаток и история не меняются.
  #v(10pt)
  #text(fill: guap-dark-blue)[LibraryDao.issueLoanAtomically]
]

#slide(title: "Программирование основных методов")[
  #text(weight: "bold", fill: guap-dark-blue)[Алгоритм 2. Возврат]
  + Найти выдачу и проверить дату возврата.
  + Если издание уже вернули, вернуть сохранённую запись без изменения остатка.
  + Иначе в одной транзакции отметить возврат и восстановить один экземпляр.
  #v(10pt)
  #text(fill: guap-dark-blue)[LibraryDao.returnLoanAtomically]
]

#slide(title: "Тестирование: заполненные формы")[
  #strip(screen([Читатель], "reader-form-filled"), screen([Книга], "book-form"), screen([Периодика], "periodical-form-filled"))
]

#slide(title: "Тестирование: выдача и возврат")[
  #pair(screen([Оформление выдачи], "loan-form"), screen([После возврата], "loans-returned"))
  #align(center)[Выдача сохранилась, повторный возврат недоступен.]
]

#slide(title: "Тестирование: рабочие каталоги")[
  #strip(screen([Читатели], "readers"), screen([Издания], "publications-table-filtered"), screen([Выдачи], "loans-table-dated"))
  #align(center)[Регистрация, фильтр по жанру и даты выдачи.]
]

#slide(title: "Тестирование: изменения и подтверждения")[
  #strip(screen([Обложка из файла], "edit-book-cover"), screen([Удаление читателя], "confirm-reader"), screen([Очистка базы], "confirm-clear"))
]

#slide(title: "Тестирование: справочники и настройки")[
  #pair(screen([Жанр связан с изданием], "catalogue-directory"), screen([Очистка подтверждена], "cleared-database"))
  #align(center)[Служебные операции проверены на временной базе.]
]

#slide(title: "Тестирование: результаты")[
  #align(center)[#text(size: 40pt, weight: "bold", fill: guap-blue)[#test-count тестов прошли]]
  #v(15pt)
  #pair(entry([Ядро: #core-test-count], [Правила, хранение и транзакции.]), entry([Приложение: #app-test-count], [Интерфейс, поиск, фильтры и даты.]))
  #v(14pt)
  #align(center)[Без ошибок и пропусков.]
]

#final-slide(contacts: [#text(size: 42pt, weight: "bold", fill: guap-red)[Спасибо за внимание]], qr-code: none)
