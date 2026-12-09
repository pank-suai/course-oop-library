#!/usr/bin/env python3
"""Verify the generated coursework PDFs against their editable sources."""
from pathlib import Path
import collections
import hashlib
import json
import re
import sys
import fitz

root = Path(__file__).resolve().parents[1]

def norm(s):
    return re.sub(r'[\s\u200b\u2060\ufeff]+', '', s)

def spans(page):
    return [s for block in page.get_text('dict')['blocks']
            for ln in block.get('lines', ()) for s in ln['spans']]

files = {'slides': 'presentation/course-oop-library.pdf', 'report': 'docs/report.pdf',
         'memo': 'prep/defense-notes.pdf'}
docs = {key: fitz.open(root / value) for key, value in files.items()}
report, pres, memo = (docs[key] for key in ('report', 'slides', 'memo'))
# Length changes with editorial revisions; validate the structure and exact
# source listings below rather than retaining a historical minimum page count.
assert len(report) > 2 and (len(pres), len(memo)) == (22, 3)
assert 'Задание' in report[1].get_text()
assert 'СОДЕРЖАНИЕ' in report[2].get_text()
required_sections = ['ВВЕДЕНИЕ', '1 Постановка задачи', '2 Разработка классов',
                     '3 Разработка приложения', '4 Тестирование', 'ЗАКЛЮЧЕНИЕ',
                     'СПИСОК ИСПОЛЬЗОВАННЫХ ИСТОЧНИКОВ',
                     'ПРИЛОЖЕНИЕ А. ИСХОДНЫЙ КОД ПРИЛОЖЕНИЯ']
assert [t[1] for t in report.get_toc() if t[0] == 1] == required_sections
assert 'Е.О.Шумова' in norm(report[0].get_text(sort=True))
assert [p.get_text().splitlines()[-1].strip() for p in report.pages(start=2)] == [str(i) for i in range(3, len(report)+1)]
for name, doc in docs.items():
    for i, pg in enumerate(doc, 1):
        assert pg.get_text().strip(), (name, i, 'blank')
        for span in spans(pg):
            if span['text'].strip():
                x0, y0, x1, y1 = span['bbox']
                assert x0 >= -0.5 and y0 >= -0.5 and x1 <= pg.rect.width + 0.5 and y1 <= pg.rect.height + 0.5, (name, i, span)

pt = [' '.join(p.get_text().split()) for p in pres]
sequence = ['Разработка настольного приложения', 'Предметная область', 'Диаграмма классов',
            'Паттерны проектирования', 'Управляющие классы', 'Разработка интерфейса',
            'Программирование основных методов', 'Тестирование']
idx = [next(i for i, text in enumerate(pt) if text.startswith(prefix)) for prefix in sequence]
assert idx == sorted(set(idx)), idx
pattern_labels = [('Репозиторий', 'MVVM'), ('Стратегия', 'Фабрика'), ('Наблюдатель', 'Состояние'), ('LoansViewModel', 'RoomLibraryService')]
pattern_pages, pattern_labels = pt[idx[3]:idx[4]], pattern_labels
assert len(pattern_pages) == len(pattern_labels)
assert all(all(label in text for label in labels) for text, labels in zip(pattern_pages, pattern_labels))
assert 'Е. О. Шумова' in pt[0] and '2026' in pt[0]
assert pt[-1] == 'Спасибо за внимание'
assert sum('Алгоритм ' in text for text in pt) == 2
assert '80 тестов прошли' in pt[-2] and 'Ядро: 18' in pt[-2] and 'Приложение: 62' in pt[-2]
body_text = ' '.join(' '.join(p.get_text().split()) for p in report)
assert 'Число автоматических тестов: 80' in body_text
assert 'Печать списков и отдельных записей' in body_text
assert 'Число автоматических проверок: 80' in ' '.join(' '.join(p.get_text().split()) for p in memo)

listed = re.findall(r'raw\(read\("\.\./([^\"]+)"\)', (root/'docs/appendix.typ').read_text())
production = {str(f.relative_to(root)) for m in ['app', 'core'] for f in (root/m/'src').rglob('*.kt')
              if f.relative_to(root).parts[2] in ('commonMain','jvmMain')}
assert len(listed) == len(set(listed)) == len(production) == 33
assert set(listed) == production, set(listed) ^ production
source = norm(''.join((root / p).read_text() for p in listed))
appendix = next(i for i, page in enumerate(report) if any(s['font'] == 'CourierNewPSMT' for s in spans(page)))
# Monospaced layout is 10 pt; Typst may fall back on individual Unicode glyphs.
seen = norm(''.join(s['text'] for p in report.pages(start=appendix) for s in spans(p) if abs(s['size'] - 10) < 0.02))
if seen != source:
    mismatch = next((i for i, (x, y) in enumerate(zip(seen, source)) if x != y), min(len(seen), len(source)))
    raise AssertionError((len(source), len(seen), mismatch, repr(source[mismatch:mismatch+60]), repr(seen[mismatch:mismatch+60])))
body = [p for p in report[:appendix] if 'Кнопка регистрации читателя в каталоге' in p.get_text()]
assert len(body) == 1
assert 'vm.discardEditorError()' in norm(body[0].get_text())

snapshot = {'teacher_task': 192210, 'slides_section_pages': dict(zip(sequence, (i+1 for i in idx))),
            'test_count': {'core': 18, 'app': 62, 'total': 80}, 'production_listings': len(listed),
            'code_characters_verified': len(seen), 'interface_listing_page': body[0].number + 1,
            'files': {k: {'path': files[k], 'pages': len(doc), 'sha256': hashlib.sha256((root/files[k]).read_bytes()).hexdigest()}
                      for k, doc in docs.items()}}
print(json.dumps(snapshot, ensure_ascii=False, indent=2))
