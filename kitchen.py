"""Free-form single vessel experiments. Run python kitchen.py trials27.txt."""
import argparse
from collections import Counter
import csv
import json
from pathlib import Path
import sys
import tempfile

import cooking_engine as engine


def catalog():
    foods = {}
    for file in ['materials24.csv', 'mext27.csv']:
        with (engine.ROOT/'physics'/file).open() as f:
            for row in csv.DictReader(f):
                foods[row['id']] = row
    return foods


FOODS = catalog()
ROLES = dict(jp01088='rice', jp01083='grain', jp12004='egg', jp14008='oil',
             jp17036='ketchup', jp11221='chicken', jp11224='chicken', thigh='chicken',
             jp13025='yogurt', jp13003='milk', jp11181='ham', jp11182='ham')
PAIRS = {'dairy': ('jp13003', 'jp13025'), 'ham': ('jp11181', 'jp11182')}


def number(x, low, high):
    value = float(x)
    if not low <= value <= high:
        raise ValueError(f'{x} は {low}〜{high} の範囲外')
    return value


def parse(text):
    trials = [[]]
    for n, line in enumerate(text.splitlines(), 1):
        parts = line.split('#')[0].split()
        if not parts:
            continue
        trial = trials[-1]
        match parts:
            case ['---'] if trial:
                trials.append([])
            case ['add', key, g, *opts] if key in FOODS and len(opts) <= 1:
                trial.append(('add', key, number(g, .01, 100000),
                              number(opts[0], 0, 300) if opts else 20))
            case [kind, g, x] if kind in PAIRS:
                mg = round(number(g, .1, 100000)*1000)
                b = round(mg*number(x, 0, 1))
                for key, amount in zip(PAIRS[kind], (mg-b, b)):
                    if 0 < amount < 10:
                        raise ValueError('配合の最小単位は10 mgです')
                    if amount:
                        trial.append(('add', key, amount/1000, 20))
            case ['heat' | 'hold' as op, sec, temp, stir] if trial:
                lo, hi = (0, 500) if op == 'heat' else (-45, 100)
                trial.append((op, number(sec, .01, 20000), number(temp, lo, hi),
                              number(stir, 0, 1)))
            case _:
                raise ValueError(f'{n}行目の食材または操作を確認してください')
    if not trials[-1] or sum(map(len, trials)) > 256:
        raise ValueError('空の試行または合計256操作超過')
    return trials


def compile_trials(trials):
    for i, trial in enumerate(trials):
        yield f'@run{i}'
        for j, (op, a, b, c) in enumerate(trial):
            if op == 'add':
                yield f'add main {a} {b} 0 {c}'
            elif op == 'heat':
                yield f'heat main - {a} {b} {c}'
            else:
                yield f'hold main {a} {b} {c}'
            duration = 45 if j == len(trial)-1 else 1
            yield f'chew main 6.2 1.2 {duration} 1.5 1'


def classify(m, h, r):
    """Heuristic evidence points. No use of trial names or sensory preferences."""
    rice = m['rice'] + m['grain']
    wet = r['water']
    options = []

    def candidate(name, required, extra):
        if all(required.values()):
            reasons = list(required) + [k for k, v in extra.items() if v]
            options.append(dict(name=name, points=len(reasons), reasons=reasons))

    if rice >= .2*sum(m.values()):
        base = {'米が投入量の20%以上': True, '糊化済み': r['gel'] > .65}
        fry = {**base, '油脂あり': r['fat'] > .018, '米を高温で攪拌': h['fry'] >= 15,
               '水分75%未満': wet < .75}
        candidate('炒飯', fry, {'卵を加熱': h['egg'] > 0, '油を添加': m['oil'] > 0})
        candidate('チキンライス', {**fry, '鶏肉を加熱': h['chicken'] > 0,
                                'ケチャップを加熱': h['ketchup'] > 0}, {})
        candidate('雑炊', {**base, '水分75%以上': wet >= .75, '米を煮た': h['boil'] > 0},
                  {'卵を加熱': h['egg'] > 0})
        candidate('親子丼風', {**base, '鶏肉を加熱': h['chicken'] > 0, '卵を加熱': h['egg'] > 0,
                            '穏やかに加熱': h['gentle'] > 0, '水分75%未満': wet < .75},
                  {'タンパク質変性': r['denatured'] > .5})
        candidate('ピラフ', {**base, '生米を油で炒めてから煮た': h['pilaf'] > 0,
                           '水分75%未満': wet < .75}, {'生米主体': m['grain'] > rice/2})
    if m['yogurt'] > sum(m.values())/2:
        candidate('ヨーグルト状', {'乳酸あり': r['lactic_mg'] > 0, '酸凝固': r['acidGel'] > .5}, {})
    options.sort(key=lambda x: -x['points'])
    fallback = '＋'.join(k for k, _ in m.most_common(3))
    title = options[0]['name'] if options and (len(options)==1 or
            options[0]['points'] > options[1]['points']) else fallback
    return title, options


def run(text):
    trials = parse(text)
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp)/'lab.mouth'
        path.write_text('\n'.join(compile_trials(trials)))
        groups = iter(engine.series(engine.physics(path, kitchen=True)))
    for i, trial in enumerate(trials):
        m, h = Counter(), Counter()
        last_hot = 0.
        for j, action in enumerate(trial):
            name, _, rows = next(groups)
            if name != f'run{i}':
                raise RuntimeError('unexpected trial order')
            r = rows[0]
            op, a, b, c = action
            hot = r['hot_s'] - last_hot
            last_hot = r['hot_s']
            if op == 'add':
                m[ROLES.get(a, a)] += b
            elif op == 'heat' and hot > 0:
                for key in ('egg', 'chicken', 'ketchup'):
                    if m[key]:
                        h[key] += hot
                if m['rice'] or m['grain']:
                    if b >= 145 and c >= .3 and r['fat'] > .018 and r['water'] < .75:
                        h['fry'] += hot
                        if m['grain'] and not m['water'] and m['oil']:
                            h['toast'] += hot
                    if 85 <= b <= 120 and m['water']:
                        h['boil'] += hot
                        if h['toast'] >= 15:
                            h['pilaf'] += hot
                            h['fry'] = 0  # reset the earlier sauté once rice starts simmering
                    if b <= 120 and c < .3:
                        h['gentle'] += hot
            title, options = classify(m, h, r)
            result = dict(trial=i+1, step=j+1, action=action, title=title,
                          candidates=options, state=r)
            if j == len(trial)-1:
                result['bite'] = list(engine.release(rows))
            yield result


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', nargs='?', type=Path)
    parser.add_argument('--find')
    parser.add_argument('--json', action='store_true')
    args = parser.parse_args()
    if args.find:
        for k, food in FOODS.items():
            if args.find in k or args.find in food.get('name', ''):
                print(k, food.get('name', ''), food.get('coverage', ''))
    else:
        try:
            results = list(run(args.source.read_text() if args.source else sys.stdin.read()))
        except ValueError as exc:
            parser.error(str(exc))
        if args.json:
            print(json.dumps(results, ensure_ascii=False, allow_nan=False))
        else:
            for item in results:
                r = item['state']
                print(item["trial"], item["step"], *item["action"], "→", item["title"],
                      f"{r['temp']:.1f}℃ 水分{r['water']:.1%} 糊化{r['gel']:.1%}",
                      ' / '.join(x['name']+' → '+'、'.join(x['reasons']) for x in item['candidates']))

                if 'bite' in item:
                    bite = item['bite']
                    end = bite[-41]
                    print(f"  {r['mass_mg']/1000:.3f} g 乳酸 {r['lactic_mg']:.1f} mg "
                          f"酸凝固 {r['acidGel']:.2f} 塩分 {r['salt_pct']:.2f}%")
                    for key in ('pepper', 'clove', 'cinnamon', 'basil'):
                        if r[key]:
                            print(f"  {key} 残存指標 {r[key]:.3f}")
                    print(f"  口内 {end['sec']:.1f}秒 ({end['stage']}) "
                          f"麦芽糖 {bite[0]['maltose']:.1f} → {end['maltose']:.1f} mg/100g")
