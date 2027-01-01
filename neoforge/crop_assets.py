"""Run with Python 3 from the checkout; stdout is the Farm translation map (ja, en)."""
import csv
import json
import re
import struct
import zlib
from pathlib import Path

here = Path(__file__).resolve().parent
resources = here / 'src/main/resources'
assets = resources / 'assets/cooking_engine'
loot = resources / 'data/cooking_engine/loot_table/blocks'
namespace = 'cooking_engine:'

# Each family shares a juvenile silhouette, with cultivar-specific fruit and seed colours.
varieties = '''
spike e4b648 rice
spike b97867 sticky_rice
spike dfa12b hard_wheat
spike eabc36 corn
spike c8af83 sesame
flower ea5143 poppy
flower f0ede0 cauliflower
flower 77a752 artichoke
flower ec92ad lotus
bulb edac56 onion
bulb b15389 red_onion
bulb e6dfc3 garlic lily_bulb
bulb e5c676 ginger
bulb 9bae56 wasabi
bulb b09365 taro peanut
bulb c66880 sweet_potato myoga
root e9eee0 daikon turnip
root b28352 burdock horikawa_burdock yam
blade 80b954 leek asparagus
blade 56a851 chive celery
head acdb57 lettuce leaf_lettuce
head 9dcb72 cabbage
head d2e679 napa_cabbage endive
head b95174 radicchio
head 88c758 bok_choy pak_choi romaine
leaf 65b746 basil shiso mustard
leaf 438846 spinach komatsuna kale
leaf 57a23c cilantro parsley arugula
round eb4938 tomato
round 83b249 muskmelon melon
round c3d772 winter_melon
long 82468f eggplant american_eggplant
long 419452 cucumber zucchini
long 82ac34 bitter_melon okra
pepper e94229 red_pepper
pepper f6c030 yellow_pepper
pepper 41a64c green_pepper
pepper df3321 chili
pepper 76b935 shishito manganji_pepper
pod e2b85f soybean chickpea
pod b95344 adzuki kidney_bean runner_bean
pod 95c749 green_pea mung_bean green_bean
pod cbaa6e fava_bean cowpea lentil lima_bean
pod 69ba44 snap_pea
mizuna 79b638 mizuna
watercress 449454 watercress
chicory c3d769 chicory
mitsuba 509b43 mitsuba
spike f9d887 soft_wheat
flower edb4ad buckwheat
spike cf964b pearl_barley
spike d7cc90 oats
spike b3a173 rye
spike d4812f dent_corn
spike ce573f quinoa
spike b33d56 amaranth
leaf 5fad56 ashitaba
blade cfd698 udo
blade 93c33c saltwort
bulb b9ce74 kohlrabi
leaf 649430 garland_chrysanthemum
leaf 6fba48 water_dropwort
leaf 347949 malabar_spinach
berry dd3f23 cherry_tomato
flower f1eed2 garlic_chive
floret 438048 broccoli
leaf 769665 mugwort
blade ce5665 rhubarb
head a75441 red_leaf_lettuce
berry de3049 strawberry
berry a4bd4e gooseberry
berry 586abd blueberry
berry b93264 raspberry
round f2bc31 yellow_watermelon
herb 859e76 sage
herb 729345 thyme
berry 3e4443 black_pepper
berry 749638 sansho
spike a27039 cumin
bulb e79727 turmeric
'''
styles = {}
for line in varieties.strip().splitlines():
    family, color, *names = line.split()
    for n, name in enumerate(names):
        styles[name] = family, int(color, 16), n


def write_json(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.with_suffix('.json').write_text(json.dumps(obj, separators=(',', ':')) + '\n')


def shade(color, light):
    return tuple(max(0, min(255, ((color >> bit) & 255) + light)) for bit in (16, 8, 0)) + (255,)


class Sprite:
    def __init__(self):
        self.rows = [bytearray(64) for _ in range(16)]

    def stamp(self, x, y, pattern, color, flip=False):
        for dy, row in enumerate(pattern.split('/')):
            for dx, light in enumerate(reversed(row) if flip else row):
                if light != '.':
                    col, height = x + dx, y - dy
                    assert 0 <= col < 16 and 0 <= height < 16, (pattern, col, height)
                    self.rows[15 - height][4*col:4*col+4] = bytes(shade(color, (-48, -25, 0, 28, 52)[int(light)]))

    def save(self, path):
        def chunk(tag, data):
            return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data))
        path.parent.mkdir(parents=True, exist_ok=True)
        header = struct.pack('>IIBBBBB', 16, 16, 8, 6, 0, 0, 0)
        rows = b''.join(b'\0' + bytes(row) for row in self.rows)
        path.with_suffix('.png').write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header) + chunk(b'IDAT', zlib.compress(rows, 9)) + chunk(b'IEND', b''))


leaf = 0x629d39
fruit = {
    'berry': '.32./3421/.10./..3./.321/..1.', 'herb': '3...2/23.21/.312./..2.3/3.221/212../.10..',
    'round': '.232./34221/32221/12110/.100.', 'long': '.2./.21/321/421/320/210/.0.',
    'pepper': '2321/3421/2210/.210/.10.', 'pod': '..3./.321/.410/320./31../0...',
    'bulb': '..2../.232./34221/32110/.100.', 'root': '.222./34221/32110/.210./.21../.1...',
    'flower': '.23.2./342232/223321/.3211./.0110.', 'spike': '.3./342/231/321/210/.1.',
    'floret': '..33../.3423./342321/121210/..21../..10..',
    'head': '..3332../.3422321/32323221/32132310/23222110/.211210./..1000..',
    'leaf': '..32./.3422/32121/23210/.310./.20..', 'blade': '.3/.2/32/31/21/20/10/10',
    'mizuna': '..3../.232./3.31./.2312/..21./.32.2/..21./..1..',
    'watercress': '.332./.321./2.1.3/21132/.21../..10.',
    'chicory': '..3../.342./.4321/34321/23421/12410/.130.',
    'mitsuba': '..32../.3421./..21../32.132/321321/.1110./..1...',
}


def greens(kind, color, age):
    sprite = Sprite()
    stamp = sprite.stamp
    top = 2 + age + age // 2
    if kind == 'watercress':
        # Rounded leaf pairs on a low, spreading runner.
        top = 2 + age
        stamp(6, top, '.32/321/.10', color)
        for y in range(top - 1):
            stamp(7, y, '20', color)
        if age >= 1:
            stamp(8, top - 1, '.32/321/10.', color)
        if age >= 2:
            stamp(3, 3, '.32../3421./.2111/...10', color)
        if age >= 3:
            stamp(8, 4, '...32./..3421/.11210/21..../0.....', color)
        if age >= 4:
            stamp(1, top - 1, '.32.32/342321/.1121./...11./....1./.....1', color)
        if age >= 5:
            stamp(9, top, '.32.32/342321/.1121./...11./....1./.....1', color, True)
        if age >= 6:
            stamp(5, 5, '.32.32/342321/.1121./...11.', color)
        if age == 7:
            stamp(6, 12, '.3./343/.2./.1.', 0xdedaae)
            stamp(1, 10, '.3./343/.2.', 0xdedaae)
    elif kind == 'chicory':
        # Pale, tightly folded spear with dark outer leaves.
        stamp(6, 2, '3..2/2311/.10.', 0x759644)
        for y in range(2, top + 1):
            stamp(7, y, '31', color)
        if age >= 1:
            stamp(6, top, '.32/341/210', color)
        for i in range(2, age + 1):
            left = i % 2 == 0
            stamp(3 if left else 8, i + 1, '32.../231../.231./..210', 0x80a54a, not left)
        if age >= 4:
            stamp(5, top, '..32../.3431./.4321./343221/234210/12410./.130..', color)
        if age >= 6:
            stamp(5, 7, '3...32/43.321/243210/134210/.2420./.1310./..10..', 0xb8c97c)
        if age == 7:
            stamp(6, 13, '.32./3421/4321/3421/2341/.230/.13.', 0xecd885)
    else:
        mizuna = kind == 'mizuna'
        stalk = 0xc1d589 if mizuna else 0x88b757
        for y in range(top):
            stamp(7, y, '21', stalk)
        if age < 2:
            stamp(5, top, '3...3/.2321/..1..' if mizuna else '.32./3212/.11.', color)
        else:
            stamp(5, top, '..3../.232./3.31./.2312/..21.' if mizuna else '..32../.3421./..21../32.132/321321/.1110.', color)
        if age >= 1:
            stamp(4, 3, '32../.21./..11' if mizuna else '332./2211/..10', color)
        if age >= 3:
            stamp(8, 4, '..32./.3421/1210./1....', color)
        if age >= 4:
            side = '3..2../.32.../213.2./..32../.2132./...21./....21/.....1' if mizuna else '..32../.3421./..21../32.132/321321/.1110./...21./....21'
            for x, flip in ((1, False), (9, True)):
                height = top - int(flip)
                for y in range(height - 6):
                    stamp(6 if not flip else 9, y, '2', stalk)
                stamp(x, height, side, color, flip)
        if age >= 5:
            stamp(2, 5, '3.2../.31.2/2132./..231/...21' if mizuna else '.33../3421./.221./..210/...1.', color)
        if age >= 6:
            stamp(9, 6, '3.2../.31.2/2132./..231/...21' if mizuna else '.33../3421./.221./..210/...1.', color, True)
        if age == 7:
            stamp(5, 15, fruit[kind], color + 0x111408)
            stamp(5, 6, '3.2.3/.323./.212./..21./..21./..21./..10.', stalk)
    return sprite


def plant(kind, color, variant, stage):
    sprite = Sprite()
    stamp = sprite.stamp
    h = [2, 4, 6, 9, 12, 14][stage]
    green = leaf + variant * 0x030801
    ripe = stage == 5
    if stage < 2:
        stamp(5, h, '32..3/.2121/..1..', green)
        if stage == 1:
            stamp(7, 2, '2/1/0', green)
        return sprite
    if kind in ('spike', 'blade'):
        for i, x in enumerate((2, 7, 12)):
            top = h - (i != 1)
            for y in range(top):
                stamp(x, y, '21', green if not ripe or kind == 'blade' else 0xab9d43)
            stamp(x - 2, top - 2, '3...2/21.21/.221./..1..', green, i == 1)
            if stage >= 4:
                stamp(x, top, fruit[kind], color if ripe else 0x8cb643, i == 2)
        return sprite
    stem = min(h, 9) if kind in ('head', 'bulb', 'root', 'leaf') else h
    for y in range(stem):
        stamp(7, y, '21', green)
    for y in range(5, stem + 1, 4):
        stamp(1, y, '3322../.2321./..1112/.....1', green, False)
        stamp(9, y + 1, '3322../.2321./..1112/.....1', green, True)
    if stage == 2:
        return sprite
    stamp(5, stem, '32..33/21.321/.2111.', green)
    if stage == 3:
        return sprite
    tint = color if ripe else 0x87aa4a
    if kind == 'herb':
        for x, y in ((1, 9), (6, 11), (10, 8)):
            stamp(x, y, fruit[kind], tint, x == 10)
            if ripe:
                stamp(x + 1, y + 3, '.3./232/.12', 0xd8b2dd)
    elif kind == 'berry':
        for x, y in ((2, 11), (10, 9), (6, 6)):
            if ripe:
                stamp(x, y, fruit[kind], tint)
                stamp(x, y + 1, '3122', 0x89b34f)
            else:
                stamp(x, y, '.3./343/.2.', 0xf7e6c5)
    elif kind in ('bulb', 'root'):
        stamp(5, 5 if kind == 'root' else 4, fruit[kind], tint, variant % 2)
    elif kind == 'head':
        stamp(4, 8, fruit[kind], tint, variant % 2)
        stamp(0, 6, '32.../231../.211./..211', green)
        stamp(11, 6, '32.../231../.211./..211', green, True)
    elif kind == 'floret':
        stamp(5, 10, '3..23/.322./.32../.32../.21../.21..', 0x86b747)
        for x, y in (((1, 11), (9, 11), (5, 14), (5, 10)) if ripe else ((5, 11),)):
            stamp(x, y, fruit[kind], tint)
            stamp(x + 1, y, '3.3./.2.2', 0x74ac4b)
    elif kind in ('flower', 'leaf'):
        stamp(5, h, fruit[kind], tint)
        if ripe:
            stamp(1, 10, fruit[kind], tint, True)
            stamp(9, 8, fruit[kind], tint)
    else:
        stamp(2, 11 - variant, fruit[kind], tint)
        stamp(9, 9 + variant, fruit[kind], tint, True)
        if ripe:
            stamp(5, 6, fruit[kind], tint, True)
    return sprite


def seed(kind, color, variant):
    sprite = Sprite()
    # Folded paper with a lit upper seam and a centred cultivar stamp.
    sprite.stamp(1, 15, '..2233322211../.344443333332./.222221111110.', 0xbc9055)
    sprite.stamp(2, 12, '122222211110/234444444320/' + '234444444421/' * 7 +
                 '134444444320/123333333210/122221111110/.1100000000.', 0xc09963)
    sprite.stamp(3, 14, '3332233221', 0xe1ba76)
    sprite.stamp(3, 2, '32......10', 0xcfab71)
    if kind == 'blade' and (color >> 8 & 255) > 185:
        sprite.stamp(6, 11, '211/221/121/211/121/211/121/211/110', 0x657b33)
    pattern = fruit[kind]
    rows = pattern.split('/')
    width = max(map(len, rows))
    x = (16 - width) // 2
    y = 7 + len(rows) // 2
    if len(rows) <= 6:
        sprite.stamp(5, y + 1, '32..23/.2112.', leaf)
        y -= 1
    sprite.stamp(x, y, pattern, color, variant % 2)
    return sprite


def model(name, sprite, block):
    folder = 'block' if block else 'item'
    path = folder + '/' + name
    sprite.save(assets / 'textures' / path)
    obj = {'parent': 'minecraft:block/crop', 'render_type': 'minecraft:cutout', 'textures': {'crop': namespace + path}} if block else {
        'parent': 'minecraft:item/generated', 'textures': {'layer0': namespace + path}}
    write_json(assets / 'models' / path, obj)
    return {'model': namespace + path}


def drops(name, food):
    # Right-click gives the kitchen's common ingredient; uprooting gives the precise cultivar.
    cultivar = {'onion': 'jp06153', 'tomato': 'jp06182', 'leek': 'jp06226', 'chive': 'jp06207'}
    def pool(item, age=None):
        entry = {'type': 'minecraft:item', 'name': namespace + item}
        result = {'rolls': 1, 'entries': [entry]}
        if age is not None:
            result['conditions'] = [{'condition': 'minecraft:block_state_property', 'block': namespace + 'crop_' + name, 'properties': {'age': str(age)}}]
        return result
    harvest = [(cultivar.get(food, food), 7)]
    extra = {'turnip': ('jp06034', 7), 'soybean': ('jp06015', 6), 'fava_bean': ('jp06124', 6)}
    if name in extra:
        harvest.append(extra[name])
    pools = [pool('seed_' + name), pool('seed_' + name, 7)]
    pools.extend(pool('food_' + product, age) for product, age in harvest)
    write_json(loot / ('crop_' + name), {'type': 'minecraft:block', 'pools': pools, 'functions': [{'function': 'minecraft:explosion_decay'}]})
    return {food, *(product for product, age in harvest)}


with (here.parent / 'minecraft/survival.tsv').open() as f:
    labels = {food: row[2] for row in csv.reader(f, delimiter='\t') if row[1] in ('追加畑', '追加水田') for food in row[4].split(',') if food}
labels.update(jp01080='イネ', jp01151='もち米', jp06245='青ピーマン', jp06247='赤ピーマン', jp06249='黄ピーマン', jp07134='温室メロン', jp07135='露地メロン')
translations = {}
shared = {}
harvestable = set()
farm = (here / 'src/main/java/cooking/engine/Farm.java').read_text()
crops = re.findall(r'(field|paddy)\("(\w+)", "(\w+)"\);', farm)
write_json(resources / 'data/minecraft/tags/block/crops', {'values': [namespace + 'crop_' + name for _, name, _ in crops]})
write_json(resources / 'data/c/tags/item/seeds', {'values': [namespace + 'seed_' + name for _, name, _ in crops]})
for group, name, food in crops:
    kind, color, variant = styles.pop(name)
    ja, en = labels[food], name.replace('_', ' ').title()
    translations['block.cooking_engine.crop_' + name] = [ja, en]
    translations['item.cooking_engine.seed_' + name] = [ja + ('の種（水田）' if group == 'paddy' else 'の種'), en + (' Seeds (Paddy)' if group == 'paddy' else ' Seeds')]
    model('seed_' + name, seed(kind, color, variant), False)
    variants = {}
    for age, stage in enumerate((0, 1, 2, 2, 3, 3, 4, 5)):
        if kind == name:
            entry = model(f'crop_{name}_{age}', greens(kind, color, age), True)
        else:
            family = 'sprout' if stage < 2 else ('grass' if kind in ('blade', 'spike') else 'bush') if stage < 4 else kind
            key = 'crop_' + (name if stage == 5 else family) + '_' + str(stage)
            if key not in shared:
                shared[key] = model(key, plant(kind, color, variant if stage == 5 else 0, stage), True)
            entry = shared[key]
        variants['age=' + str(age)] = entry
    write_json(assets / 'blockstates' / ('crop_' + name), {'variants': variants})
    harvestable.update(drops(name, food))
assert not styles, styles
assert labels.keys() == harvestable, labels.keys() ^ harvestable
print(json.dumps(translations, ensure_ascii=False))
