#!/usr/bin/env python3
"""Refresh defense evidence from a successful local desktop build (not from mocks)."""
from pathlib import Path
from collections import Counter
from xml.etree import ElementTree as ET
import re
import subprocess
import tempfile
import shutil
from PIL import Image

root = Path(__file__).resolve().parents[1]
images = root / 'docs/images'
reports = root / 'app/build/reports/ui-design'
slides = root / 'presentation/screens'
slides.mkdir(exist_ok=True)
chrome = Path('/Applications/Google Chrome.app/Contents/MacOS/Google Chrome')
counts = Counter()
totals = {}
for m in ('core', 'app'):
    suites = list((root / m / 'build/test-results/jvmTest').glob('TEST-*.xml'))
    assert suites, m
    totals[m] = 0
    for p in suites:
        item = ET.parse(p).getroot()
        assert all(int(item.get(key, '0')) == 0 for key in ('failures', 'errors', 'skipped')), p
        name = item.get('name').split('[')[0].split('.')[-1]
        count = int(item.get('tests'))
        assert count > 0 and not counts[name], name
        totals[m] += count
        counts[name] += count
    report = root / m / 'build/reports/tests/jvmTest/index.html'
    with tempfile.TemporaryDirectory(prefix='oop-chrome-') as d:
        shot = Path(d) / 'summary.png'
        subprocess.run([str(chrome), '--headless', '--disable-background-networking', '--no-first-run',
                        '--no-default-browser-check', f'--user-data-dir={d}/profile', '--window-size=1280,800',
                        f'--screenshot={shot}', report.as_uri()], check=True, capture_output=True, timeout=30)
        with Image.open(shot) as im:
            assert im.size == (1280, 800)
            im.crop((46, 143, 1100, 366)).save(images / f'{m}-test-report.png')

test_info = root / 'docs/test-data.typ'
s = test_info.read_text()
known = set(re.findall(r'name: "(\w+)"', s))
assert known == set(counts), (known - set(counts), set(counts) - known)
s = re.sub(r'(name: "(\w+)", count: )\d+', lambda x: x[1] + str(counts[x[2]]), s)
for name, value in {'test-count': sum(totals.values()), 'core-test-count': totals['core'], 'app-test-count': totals['app']}.items():
    s, n = re.subn(rf'(?m)^#let {name} = \d+$', f'#let {name} = {value}', s)
    assert n == 1, name
test_info.write_text(s)

screens = {
    'readers-empty', 'publications-empty', 'loans-empty', 'directory-empty', 'settings',
    'reader-form-empty', 'book-form-empty', 'periodical-form-empty', 'loan-form-empty',
    'readers', 'publications-table-filtered', 'loans-table-dated', 'reader-form-filled',
    'book-form', 'periodical-form-filled', 'loan-form', 'loans-returned', 'catalogue-directory',
    'cleared-database', 'edit-book-cover', 'confirm-reader', 'confirm-clear',
}
for name in sorted(screens | {'publications-with-covers', 'search-no-results', 'reader-error', 'loans'}):
    p = reports / f'{name}.png'
    shutil.copyfile(p, images / p.name)
    if name not in screens:
        continue
    with Image.open(p) as im:
        assert im.size == (1024, 768), (name, im.size)
        if 'form' in name or name.startswith(('confirm-', 'edit-')):
            # The real Compose capture is the full scene. Crop to the dialog's
            # bright panel and retain its border; do not redraw any pixels.
            rgb = im.convert('RGB')
            yy = [y for y in range(768) if min(rgb.getpixel((512, y))) >= 200]
            xx = [x for x in range(1024) if min(rgb.getpixel((x, 384))) >= 200]
            assert len(yy) > 85 and len(xx) > 180, name
            crop = (min(xx) - 6, max(0, min(yy) - 7), max(xx) + 7, min(768, max(yy) + 8))
        else:
            crop = (235, 16, 1009, 570 if name.endswith('-empty') else 753)
        im.crop(crop).save(slides / p.name)
print(f'{sum(totals.values())} tests passed: {totals}; {len(screens)} screenshots ready; zero failures, errors or skips.')
