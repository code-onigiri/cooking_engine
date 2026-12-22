"""python import_mext.py /path/to/workbooks   (requires openpyxl)"""
import csv
import hashlib
from pathlib import Path
import re
import sys

import openpyxl

HASHES = {
    '02': '0d5a77077dd6cd91cbc2e6e317b8b218a38728c409eed452f1c10635a0d3099c',
    '13': '099bdadb4a980df503e7a3dd057e49a69b68315b67012a3358b9a6d06984e137',
    '15': '2106a7583dd54baba85ae3d000bfd0476090236f3c6018f90bc3e44df4f896c5',
}


def load(folder, n):
    path = folder / f'm{n}.xlsx'
    if hashlib.sha256(path.read_bytes()).hexdigest() != HASHES[n]:
        raise ValueError(path)
    book = openpyxl.load_workbook(path, read_only=True, data_only=True)
    rows = {str(r[1]): r for r in book.worksheets[0].values
            if re.fullmatch('[0-9]{5}', str(r[1]))}
    book.close()
    return rows


def record(key, row, carbs, acids):
    name = ' '.join(row[3].split()).replace(',', '、')
    fields = [row[i] for i in (7, 12, 9, 60)] + list(carbs[6:14]) + [
        acids[i] for i in (8, 17, 12, 14)]
    flags, values = [], []
    for x in fields:
        s = str(x).strip()
        try:
            values.append(max(0., float(s.strip('()'))))
            flags.append('e' if '(' in s else 'v')
        except ValueError:
            values.append(0.)
            flags.append('t' if 'Tr' in s else '?')
    w, f, p, salt, starch, glu, fru, gal, suc, malt, lac, tre, la, ci, su, ma = values
    sugar = sum(values[5:12])
    total = w + f + p + salt + starch + sugar
    scale = 100 / max(100, total + la + ci + su + ma)
    parts = [round(x * scale, 7) for x in (w, f, p, starch, sugar, salt)]
    if sum(parts) > 100:
        parts[parts.index(max(parts))] -= round(sum(parts)-100, 7)
    rest = max(0, round(100 - sum(parts), 7))
    cooked = int(bool(re.search('めし|ゆで|蒸し|かゆ', name)))
    tail = [min(1, la*scale/rest) if rest else 0, 0, suc/sugar if sugar else 0,
            min(1, ci*scale/rest) if rest else 0, *(x*scale/100 for x in (glu, fru, malt, su, ma))]
    return ['jp'+key, *parts, rest, cooked, 0, key, int(key.startswith('13')), 0,
            *(round(x, 9) for x in tail), ''.join(flags), round(scale, 8), name]


if __name__ == '__main__':
    main, carbs, acids = [load(Path(sys.argv[1]), i) for i in HASHES]
    empty = [None]*18
    root = Path(__file__).parent / 'physics'
    header = (root/'materials24.csv').read_text().splitlines()[0]
    with (root/'mext27.csv').open('w', newline='') as out:
        out.write(header+',sucroseShare,citricShare,glucose,fructose,maltose,succinic,malic,coverage,scale,name\n')
        writer = csv.writer(out, lineterminator='\n')
        for k, r in main.items():
            writer.writerow(record(k, r, carbs.get(k, empty), acids.get(k, empty)))
