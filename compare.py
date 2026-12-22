"""Build a self-contained comparison of the bundled demo scenarios."""
from cooking_engine import ROOT, simulate
from pathlib import Path
import csv
import json

groups = {}
for r in simulate((ROOT / 'demo.csv').read_text()):
    groups.setdefault(r['trial'], []).append(r)
with (ROOT / 'sensitivity.csv').open() as f:
    sweep = list(csv.DictReader(f))
page = (ROOT / 'viewer.html').read_text()
Path('compare26.html').write_text(page.replace('/*DATA*/', json.dumps(
    [groups, sweep], separators=(',', ':'))))
