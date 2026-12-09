#!/usr/bin/env python3
"""Compile the Typst body and add the vector title page and task page in front."""
from pathlib import Path
import subprocess
import tempfile
import fitz

root = Path(__file__).resolve().parents[1]
output = root / 'docs/report.pdf'
with tempfile.TemporaryDirectory(prefix='oop-report-build-') as td:
    body_path = Path(td) / 'body.pdf'
    subprocess.run(['typst', 'compile', '--root', '.', '--creation-timestamp', '0',
                    'docs/index.typ', str(body_path)], cwd=root, check=True)
    with fitz.open(body_path) as body, fitz.open(root / 'docs/titlepage.pdf') as title, \
            fitz.open(root / 'docs/taskpage.pdf') as task, fitz.open() as final:
        assert len(body) > 0 and len(title) == 1 and len(task) == 1
        expected = 3
        for pg in body:
            assert pg.get_text().splitlines()[-1].strip() == str(expected), (pg.number, expected)
            expected += 1
        final.insert_pdf(title)
        final.insert_pdf(task)
        final.insert_pdf(body, links=True)
        # insert_pdf shifts internal links, but not document outline destinations.
        outline = body.get_toc(simple=False)
        for entry in outline:
            entry[2] += 2
            if entry[3].get('kind') == fitz.LINK_GOTO:
                entry[3]['page'] += 2
        final.set_toc(outline)
        final.set_metadata(body.metadata)
        final.set_page_labels([{'startpage': 0, 'style': 'D', 'firstpagenum': 1}])
        final.save(output, garbage=4, deflate=True)
print(output)
