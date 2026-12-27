#!/usr/bin/env python3
"""Enforce centralized programmatic UI; block screen-specific styles/layouts."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
source=root/'app/src/main'
ui=source/'java/com/anka/teklif/AnkaUi.java'
assert ui.is_file(), 'AnkaUi missing'
assert not list((source/'res').glob('layout*/*.xml')), 'Screen layout XML is not allowed'
for p in (source/'java').rglob('*.java'):
    if p==ui: continue
    text=p.read_text()
    for token in ('new TextView(', 'new LinearLayout(', 'new ScrollView(', 'new EditText(', 'new GradientDrawable(', 'new PdfDocument(', 'setContentView('):
        assert token not in text, f'UI outside AnkaUi: {p}: {token}'
print('ANKA centralized UI gate passed')
