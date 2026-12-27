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
import base64
asset_file=source/'assets/reference_art.txt'
required={'product_camera','product_xvr','product_disk','product_cable','wizard_camera','wizard_xvr','wizard_disk'}
assets={}
for entry in asset_file.read_text().splitlines():
    key,encoded=entry.split('=',1)
    raw=base64.b64decode(encoded,validate=True)
    assert raw[:4]==b'RIFF' and raw[8:12]==b'WEBP', f'Invalid reference artwork: {key}'
    assets[key]=raw
assert required == assets.keys(), f'Only unchanged product photos may be raster assets: {assets.keys()}'
text=ui.read_text()
for forbidden in ('new AlertDialog.Builder', 'new android.app.DatePickerDialog', 'new Spinner(', 'Toast.makeText(', 'ReferenceStage', 'artwork("hero"', 'artwork("stat_', 'artwork("tile_'):
    assert forbidden not in text, f'Centralized vector/popup rule violated: {forbidden}'
assert text.count('new Dialog(a)') == 1, 'All owned dialogs must use the same panel' 
print('Reference artwork gate passed')
