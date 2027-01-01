"""Regenerate the 1.21.1 in-world processing batches from Supply594's survival routes."""

import csv
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
RECIPES = HERE / 'src/main/resources/data/cooking_engine/recipe'
BATCHES = HERE / 'src/main/resources/cooking/batches.tsv'


def tables():
    with (HERE.parent / 'java/foods.tsv').open(encoding='utf8') as f:
        families = {row[0]: row[1] for row in csv.reader(f, delimiter='\t')}
    java = (HERE / 'src/main/java/cooking/engine/Ingredients.java').read_text(encoding='utf8')
    vanilla = {key: 'minecraft:' + item.lower() for item, key in
               re.findall(r'Map.entry\(Items\.(\w+),\s*"(\w+)"\)', java)}
    units, groups = java.split('switch(CookingEngine.family(id))')

    def cases(text):
        return {name: int(weight) for names, weight in re.findall(r'case (["\w, ]+) -> (\d+);', text)
                for name in re.findall(r'"(\w+)"', names)}

    weights = cases(units)
    defaults = cases(groups)
    fallback = int(re.search(r'default -> (\d+);', groups)[1])
    grams = {key: weights.get(key, defaults.get(group, fallback)) for key, group in families.items()}
    if vanilla.get('egg') != 'minecraft:egg' or grams['water'] != 1000 or not defaults:
        raise ValueError('Cannot read ingredient mappings from Ingredients.java')
    return vanilla, grams


def routes():
    steps = {}
    with (HERE.parent / 'minecraft/survival.tsv').open(encoding='utf8') as f:
        rows = csv.reader(f, delimiter='\t')
        next(rows)
        for _, kind, name, procedure, direct, processed, _, inputs in rows:
            if kind == '加工' and (direct or not inputs):
                raise ValueError(name)
            for key in filter(None, (direct + ',' + processed).split(',')):
                if key in steps:
                    raise ValueError('Duplicate ingredient: ' + key)
                steps[key] = kind, inputs.split(',') if inputs else [], procedure
    return steps


# Former furnace-only foods roast or dry in the smoke oven when no older batch
# mapping exists. Vanilla smelting recipes are never generated or modified.
HEAT = set('''jp09004 jp11186 jp10049 jp10156 jp10203 jp11222 jp11315 jp04038
              jp05018 jp05035 jp05040 jp14016 jp10092 jp16014 jp16017'''.split())
# Allow for discarded water, skins and pulp in concentrated products.
PORTIONS = {
    'starch': 4, 'jp02033': 4, 'jp02035': 2, 'jp01120': 3, 'jp01116': 2,
    'jp01161': 2, 'jp14003': 5, 'jp14005': 5, 'jp14002': 2, 'jp04060': 2,
    'shiitake': 5, 'jp06172': 4, 'jp07008': 3, 'jp07082': 3, 'jp07117': 4,
    'jp10209': 2, 'jp11188': 2, 'jp13050': 7, 'cheese': 4, 'jp13057': 4,
    'jp16046': 5, 'jp16020': 2, 'jp16010': 2, 'jp16011': 2,
}


STATIONS = {}
for _station, _keys in {
    'mill': '''flour jp01015 wheat jp01018 starch grain jp01083 jp01161 jp01114 jp01158 jp01120 jp01121 jp04030 jp03011 jp17073 jp17072 jp17077 jp17079 jp17075 jp17056 jp17057 jp17061 jp17068 jp06172 mince jp11089 jp11163 jp11230 crumb jp01079''',
    'press': '''oil jp14002 jp14003 jp14005 jp04052 jp04051 tofu jp04032 jp04033 jp07156 jp07042 jp07149 jp05042 jp05037 cheese jp13050 jp13057 jp13058 jp11194 jp01063 jp01127 jp01074 jp01075 jp01160 jp14018 butter jp14017''',
    'fermenter': '''jp01116 jp04046 jp17044 jp17045 jp17046 soy jp17106 jp17004 jp17082 jp17083 jp01076 jp13025 jp13035 jp13055 jp13038 jp13039 jp11181 jp11182 jp11187 jp11188 jp16002 jp17053 jp16006 jp16010 jp16011 jp16013 jp16025 jp16050 jp17015 jp17016 jp17017 jp17018 jp17090 jp17091 jp06070 jp06235''',
    'smoke_oven': '''loaf jp01026 jp01031 jp01034 jp01213 jp01036 jp01148 jp01032 sponge jp11176 jp11175 jp11183 jp11186 jp11192 jp11315 porkRoast jp11222 thighRoast jp11253 jp11288 jp15094 jp15051 jp15058 jp09004 jp04038 jp10136 jp10156 jp10206 jp10049''',
    'batch_kettle': '''rice jp01088 jp01154 jp01170 jp01117 jp01039 jp01044 jp01048 jp01049 jp01051 jp01053 jp01064 jp01128 jp04024 jp04059 jp04091 jp04039 jp04040 cream jp13014 skim jp13056 jp13013 jp17051 stock409 jp12005 jp12011 jp12015 jp17034 ketchup jp17036 jam jp07154 jp17006 jp17029 jp17031 jp17005 jp17001 jp03024 jp04002 jp04008 jp04013 jp04018 jp04066 jp04069 jp04093 jp04094''',
}.items():
    STATIONS.update((key, _station) for key in _keys.split())


MANUAL_DOUGH = {'jp01038', 'jp01047', 'jp01149'}


def station(key, procedure, legacy):
    if key in MANUAL_DOUGH:
        return 'worktop'
    if key in legacy:
        return legacy[key]
    if key in HEAT:
        return 'smoke_oven'
    if re.search(r'発酵|熟成|発芽|塩漬|酢漬|漬ける|漬物|保温', procedure):
        return 'fermenter'
    if re.search(r'圧搾|搾る|絞る|押し出|分離|凝固|攪拌|泡立て|練る|練り|成形', procedure):
        return 'press'
    if re.search(r'製粉|粉砕|微粉砕|磨砕|挽く|挽き|砕く|すりおろ|刻む', procedure):
        return 'mill'
    if re.search(r'乾燥|干し|燻|焼く|焼き|炙る|煎る|煎り|焙|凍結', procedure):
        return 'smoke_oven'
    return 'batch_kettle'


def generate():
    _, grams = tables()
    steps = routes()
    legacy = STATIONS
    steps['oil'] = ('加工', ['jp05017'], 'ゴマを圧搾する')
    steps['jp17061'] = ('加工', ['turmeric_powder', 'cumin_powder', 'jp17073', 'jp17079', 'jp17068', 'jp17075', 'jp06052'], '香辛料を粉砕して混ぜる')
    dependencies = {}
    batches = {}

    for key, (kind, inputs, procedure) in steps.items():
        if kind != '加工':
            dependencies[key] = inputs
            continue
        primary = inputs[0]
        amount = grams[key] - sum(grams[i] for i in inputs[1:])
        portions = max(PORTIONS.get(key, 1), -(-amount // grams[primary]))
        items = [primary] * portions + inputs[1:]
        if key in ('tofu', 'jp04032', 'jp04033'):
            items[items.index('salt')] = 'nigari'
        if key == 'oil':
            items = ['jp05017'] * 3
        count = 1
        if len(items) > 9 or count * grams[key] > sum(grams[i] for i in items if i != 'nigari'):
            raise ValueError(f'Invalid batch: {key} from {items}')
        dependencies[key] = items
        batches[key] = count, items, station(key, procedure, legacy)

    # Non-processing routes are renewable harvests, trades or vanilla items.
    # Include their stated prerequisites too; do not assume a missing output
    # can be bought, or let an unseeded cycle pass as a valid supply chain.
    reachable = {'nigari'}
    while True:
        added = {key for key, items in dependencies.items() if key not in reachable
                 and (steps[key][0] != '加工' or key in batches) and reachable.issuperset(items)}
        if not added:
            break
        reachable.update(added)
    if not reachable.issuperset(steps):
        raise ValueError('Unreachable ingredients: ' + ', '.join(sorted(steps.keys() - reachable)))

    rows = [f'{key}\t{count}\t{",".join(items)}\t{device}'
            for key, (count, items, device) in batches.items()]
    # Brine crystallization is manual data rather than a survival.tsv crop route.
    rows.append('salt\t1\tbrine\tbatch_kettle')
    BATCHES.parent.mkdir(parents=True, exist_ok=True)
    BATCHES.write_text('\n'.join(rows) + '\n', encoding='utf8')

    removed = 0
    for stale in list(RECIPES.glob('processed_*.json')) + [RECIPES / 'salt_from_brine.json']:
        if stale.exists():
            stale.unlink()
            removed += 1
    kitchen = RECIPES.parent / 'advancement' / 'kitchen.json'
    if kitchen.exists():
        kitchen.unlink()
        removed += 1
    return len(rows), removed


if __name__ == '__main__':
    count, removed = generate()
    print(f'{count} in-world processing batches; removed {removed} obsolete grid recipes/advancements')
