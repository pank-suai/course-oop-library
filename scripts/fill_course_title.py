#!/usr/bin/env python3
"""Fill the original title from the algorithms coursework without redrawing the form."""
from pathlib import Path
import argparse
import fitz

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('original', type=Path, help='course-algs/docs/titlepage.pdf')
parser.add_argument('--font', type=Path, required=True, help='Times New Roman regular .ttf')
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
output = root / 'docs/titlepage.pdf'
with fitz.open(args.original) as doc:
    assert len(doc) == 1
    page = doc[0]
    assert not page.get_images(), 'expected an unsigned vector title page'
    fields = ['Доцент, к.т.н', 'В.А. Матьяш', 'Алгоритмы и структуры данных']
    for key in fields:
        targets = page.search_for(key)
        assert len(targets) == 1, (key, targets)
        page.add_redact_annot(targets[0], fill=False, cross_out=False)
    page.apply_redactions(images=0, graphics=0, text=0)
    font = fitz.Font(fontfile=str(args.font))
    page.insert_font(fontname='TitleTNR', fontfile=str(args.font))
    def centered(value, center, baseline, size=12):
        x = center - font.text_length(value, fontsize=size) / 2
        assert 70 <= x < center < center*2-x < page.rect.width - 22, (value, x)
        page.insert_text((x, baseline), value, fontsize=size, fontname='TitleTNR', color=(0, 0, 0))
    centered('Старший преподаватель', (85.0+247.9)/2, 279.84)
    centered('Е.О. Шумова', (415.7+567.1)/2, 279.84)
    centered('на тему:', 327.8, 405.9)
    centered('Разработка настольного приложения для организации взаимодействия', 327.8, 426.0)
    centered('объектов библиотечной информационной системы', 327.8, 440.2)
    centered('Объектно-ориентированное программирование', 327.8, 511.44)
    doc.set_metadata({'title': 'Титульный лист. Курсовой проект по ООП', 'author': 'Панков В. Д.'})
    doc.save(output, garbage=4, deflate=True)
print(output)
