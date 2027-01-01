# uv run --with pillow appliance_art.py
import json
from pathlib import Path
from PIL import Image

root = Path(__file__).parent / 'src/main/resources/assets/cooking_engine'
textures = {name: 'cooking_engine:block/table_' + name for name in ('maple', 'oak', 'tools')}


def paint(name, palette, rows):
    colors = [bytes.fromhex(c) for c in palette.split()]
    rows = rows.split()
    assert len(rows) == 16 and all(len(row) == 16 for row in rows)
    pixels = b''.join(colors[int(c, 16)] for row in rows for c in row)
    Image.frombytes('RGB', (16, 16), pixels).save(root / f'textures/block/appliance_{name}.png')
    textures[name] = 'cooking_engine:block/appliance_' + name


# Rolled lip, brushed side, shadow under the waist and a riveted foot.
metal = '''
4555554455555444
2333333333333332
3444333334443332
3443333333443332
3433333333333332
3333333333333322
3333322333333322
2333222333332222
2222222222222221
1222112222112221
1111111111111110
4554444445444443
2333333333333332
2322222222222232
2212222112222121
1111111111111110
'''
iron = '15171d 22252d 30343e 414852 626d76 8b989c'
steel = '364047 556067 74878b 98aaac c3d1ce e6f0e2'
cream = '48545a 778888 9faeaa cad3c7 e7e9d5 fff9e0'
paint('iron', iron, metal)
paint('steel', steel, metal)
paint('cream', cream, metal)
paint('celadon', '233840 335358 467476 659991 90bcb0 c1dec4', metal)
paint('clay', '381e20 592b22 7a3928 a24d31 c96c40 e49358 f9c983', '''
5655555655556555
3222222222222223
4554444444445444
4344433444434443
3323333333332333
2222222222222222
6655665566556655
2552255225522552
2222222222222222
3334333333333433
3444333333333333
3333333333322333
2233333223333222
2222222222222222
1122211112221111
0111111111111110
''')
paint('bamboo', '533323 75462b 99643a be8749 dba65d f2c87b ffe3a0', '''
5556555555655555
3223332333332332
1211111111111121
4645444454544454
3534455443444534
3423334433433334
2221222222221222
4544455544445454
3433444443433434
1121111111111211
5655556555555556
3344433344333344
2323333223333233
4544455544544455
3333334333433334
1111121111112111
''')
# Concentric seasoning marks, also used for the bright lining of stainless pots.
bowl = '''
0000011111100000
0001122222211000
0012233333322100
0123344333333210
0123433333333210
1234333223333321
1233332222333321
1233322222233321
1233322222233321
1233332222333321
1233333223333321
0123333333333210
0123333333333210
0012233333322100
0001122222211000
0000011111100000
'''
paint('seasoned', iron, bowl)
paint('lining', steel, bowl)
paint('grill', iron, '''
1111111111111111
1444444444444431
1322222222222221
1311111111111121
1344444444444321
1322222222222221
1311111111111121
1344444444444321
1322222222222221
1311111111111121
1344444444444321
1322222222222221
1311111111111121
1344444444444321
1222222222222221
1111111111111111
''')
paint('basket', '452a20 845032 ad733c cb914c e5b367 f9d58b', '''
2222222222222222
2444454444445442
2353353353353352
2340040040040042
2341141141141142
2343343343343342
2350050050050052
2341141141141142
2343343343343342
2340040040040042
2351151151151152
2343343343343342
2340040040040042
2341141141141142
2333333333333332
2222222222222222
''')
paint('burner', iron + ' 724333 a55a39', '''
3444443344444443
4322222222222234
4211111441111124
4211166336611124
4211622332261124
4216221331226124
4216210000126124
4243330000333424
4243330000333424
4216210000126124
4216221331226124
4211622332261124
4211166336611124
4211111441111124
4322222222222234
3333333333333333
''')
paint('glass', '15171d 22252d 293640 344956 49606a 758c91 a4b7b4', '''
1444444444444441
4100000000000014
4022234422233224
4022344222332224
4023442223322224
4034422233222224
4023222332222224
4022223322222224
4022233222222224
4011111111111114
4055555555555554
4022222222222224
4111111111111114
1444444444444441
1111111111111111
0000000000000000
''')
paint('drain', steel, '''
1111111111111111
1222222222222221
1234444444444321
1233333333333321
1233333333333321
1233322222233321
1233324114233321
1233321001233321
1233321001233321
1233324114233321
1233322222233321
1233333333333321
1233333333333321
1233333333333321
1222222222222221
1111111111111111
''')

parts = []
used = {}


def box(x, y, z, X, Y, Z, side, cap=None, **overrides):
    faces = {}
    for face, u, v, w, h in [('north', 16-X, 0, X-x, Y-y), ('south', x, 0, X-x, Y-y),
                             ('west', z, 0, Z-z, Y-y), ('east', 16-Z, 0, Z-z, Y-y),
                             ('up', x, z, X-x, Z-z), ('down', x, 16-Z, X-x, Z-z)]:
        region = overrides.get(face, (cap or side) if face in ('up', 'down') else side)
        if region is None:
            continue
        # Open doors swing in front of the block. Anchor UVs to the panel, not world Z.
        u, v = min(max(u, 0), 16-w), min(max(v, 0), 16-h)
        if isinstance(region, tuple):
            region, u, v = region
        assert 0 <= u < u+w <= 16 and 0 <= v < v+h <= 16
        used[region] = textures[region]
        faces[face] = {'texture': '#' + region, 'uv': [u, v, u+w, v+h]}
    parts.append({'from': [x, y, z], 'to': [X, Y, Z], 'faces': faces})


def piece(name, elements, particle):
    keys = {f['texture'][1:] for e in elements for f in e['faces'].values()} | {particle}
    data = {'parent': 'minecraft:block/block', 'elements': elements,
            'textures': {'particle': '#' + particle, **{key: textures[key] for key in sorted(keys)}}}
    (root / 'models/block' / (name + '.json')).write_text(json.dumps(data) + '\n')


def save(name, particle, hinge=None, drawer=None):
    model = 'cooking_engine:block/' + name
    shell = model
    if hinge is not None:
        # Keep a complete inventory model, but render the working mechanism separately in the world.
        shell += '_open'
        piece(name + '_open', parts[:hinge], particle)
        piece(name + '_moving', parts[hinge:drawer], particle)
        if drawer is not None:
            piece(name + ('_whisk' if name == 'mixer' else '_drawer'), parts[drawer:], particle)
    variants = {'facing=' + side: {'model': shell, 'y': angle}
                for side, angle in zip(('north', 'east', 'south', 'west'), (0, 90, 180, 270))}
    item = {'parent': model}
    if name.endswith('frying_pan') or name in ('wok', 'cutting_board'):
        # The item renderer draws the block and its saved food in the same transform.
        item = {'parent': 'minecraft:builtin/entity', 'textures': {'particle': textures[particle]},
                'display': {
                    'gui': {'rotation': [35, 135, 0], 'translation': [0, 2, 0], 'scale': [.60]*3},
                    'ground': {'translation': [0, 3, 0], 'scale': [.4]*3},
                    'fixed': {'rotation': [90, 0, 0], 'scale': [.7]*3},
                }}
        for hand in ('righthand', 'lefthand'):
            item['display']['firstperson_' + hand] = {
                'rotation': [14, 155, 0], 'translation': [-4, 7, -3], 'scale': [.56]*3}
            item['display']['thirdperson_' + hand] = {
                'rotation': [90, 180, 0], 'translation': [0, 9, 4], 'scale': [.63]*3}
    for folder, data in [('blockstates', {'variants': variants}),
                         ('models/item', item),
                         ('models/block', {'parent': 'minecraft:block/block', 'elements': parts,
                                           'textures': {'particle': '#' + particle, **used}})]:
        (root / folder / (name + '.json')).write_text(json.dumps(data) + '\n')
    used.clear()
    parts.clear()


brass = ('tools', 7, 1)
wood = ('oak', 3, 8)
# A breadboard with end caps and a hanging hole in one corner.
box(1, 0, 1, 15, 2, 2, 'oak', 'maple')
box(1, 0, 2, 2, 2, 3, 'oak', 'maple')
box(3, 0, 2, 15, 2, 3, 'oak', 'maple')
box(1, 0, 3, 15, 2, 15, 'oak', 'maple')
box(0, 0, 1, 1, 2, 15, 'oak', 'oak')
box(15, 0, 1, 16, 2, 15, 'oak', 'oak')
box(1, 0, 0, 15, 2, 1, 'oak', 'maple')
box(1, 0, 15, 15, 2, 16, 'oak', 'maple')
save('cutting_board', 'maple')


def ring(y, top, material, cut=0):
    for z in (0, 15):
        box(cut, y, z, 16-cut, top, z+1, material, (material, 0, 0))
    for x in (0, 15):
        box(x, y, max(1, cut), x+1, top, 16-max(1, cut), material, (material, 0, 0))
    if cut:
        for x in (1, 16-cut):
            for z in (1, 16-cut):
                box(x, y, z, x+cut-1, top, z+cut-1, material, (material, 0, 0))


def vessel(floor, top, material, lining, cut=2):
    # Step the underside in, leaving the serving plane at full diameter.
    box(3, 0, 3, 13, floor-1, 13, (material, 3, 12), material, up=None)
    for z, Z, inset in [(0, 1, cut), (1, cut, 1), (cut, 16-cut, 0),
                        (16-cut, 15, 1), (15, 16, cut)]:
        box(inset, floor-1, z, 16-inset, floor, Z, (material, 0, 9), lining)
    ring(floor, top, material, cut)


def handle(y, grip):
    # Corner-mounted tang and insulated grip run along the outside of the lip.
    box(0, y, 2, 2, y+1, 4, 'steel')
    box(0, y+1, 2, 2, y+2, 10, grip)
    box(0, y+1, 10, 2, y+2, 11, brass)


def cookware(name, inset, floor, top, pan):
    metal, lining = ('iron', 'seasoned') if pan else ('steel', 'lining')
    end = 16-inset
    box(inset+2, 0, inset+2, end-2, floor-1, end-2, (metal, 2, 12), metal, up=None)
    for a, b, cut in [(inset, inset+1, 3), (inset+1, inset+3, 1),
                      (inset+3, end-3, 0), (end-3, end-1, 1), (end-1, end, 3)]:
        box(inset+cut, floor-1, a, end-cut, floor, b, (metal, 0, 9), lining)
    for low, high in [(floor, top-1), (top-1, top)]:
        side = (metal, 0, 1 if high < top else 0)
        for z in (inset, end-1):
            box(inset+3, low, z, end-3, high, z+1, side, metal)
        for x in (inset, end-1):
            box(x, low, inset+3, x+1, high, end-3, side, metal)
        for x in (inset+1, end-3):
            for z in (inset+1, end-3):
                box(x, low, z, x+2, high, z+2, side, metal)
    if pan:
        box(7, top-1, inset-2, 9, top, inset, ('steel', 4, 2))
        box(7, top, inset-7, 9, top+1, inset-1, wood)
        box(7, top, inset-1, 9, top+1, inset, brass)
        if not inset:
            box(6, top, 15, 10, top+1, 16, 'steel')
    else:
        for x in (inset, end-1):
            for z in (5, 10):
                box(x, top, z, x+1, top+1, z+1, brass)
            box(x, top+1, 5, x+1, top+2, 11, wood if inset else 'iron')
    save(name, metal)


cookware('small_frying_pan', 2, 2, 4, True)
cookware('frying_pan', 1, 2, 4, True)
cookware('large_frying_pan', 0, 2, 6, True)
cookware('small_pot', 2, 3, 7, False)
cookware('large_pot', 0, 4, 12, False)
vessel(3, 6, 'iron', 'seasoned', 3)
handle(6, ('oak', 3, 3))
box(14, 6, 6, 16, 7, 10, 'steel')
save('wok', 'iron')
vessel(3, 7, 'steel', 'lining')
handle(7, ('iron', 0, 6))
save('saucepan', 'steel')
vessel(4, 11, 'steel', 'lining')
for x in (0, 15):
    for z in (5, 10):
        box(x, 11, z, x+1, 12, z+1, 'steel')
    box(x, 12, 5, x+1, 13, 11, 'iron')
save('stockpot', 'steel')
vessel(3, 8, 'clay', 'clay', 3)
for x in (0, 14):
    box(x, 8, 5, x+2, 9, 11, ('clay', 0, 2))
save('clay_pot', 'clay')
box(2, 0, 2, 14, 2, 14, 'steel', up=None)
box(1, 2, 1, 15, 5, 15, ('bamboo', 1, 7), 'bamboo', up=None)
box(0, 5, 0, 16, 6, 16, ('bamboo', 0, 9), 'basket')
ring(6, 10, 'bamboo')
save('steamer', 'bamboo')
# The collar bridges the rim of the pot or basket below to the next tier.
ring(0, 5, 'bamboo', 2)
box(1, 5, 1, 15, 6, 15, 'bamboo', 'basket')
piece('steamer_collar', parts, 'bamboo')
parts.clear()
used.clear()
box(0, 0, 0, 16, 2, 16, ('iron', 0, 8), 'grill')
ring(2, 3, 'iron')
for x in (0, 15):
    box(x, 3, 5, x+1, 4, 11, wood)
save('griddle', 'iron')

# Front is north. Knobs and handles sit in the recessed face, inside the block.
def feet(material):
    for x in (1, 12):
        for z in (2, 12):
            box(x, 0, z, x+3, 2, z+3, material, up=None)


def knobs(y):
    for x in (2, 7, 12):
        box(x, y, 0, x+2, y+2, 1, 'iron', north=('tools', 7, 1))


feet('iron')
box(0, 2, 1, 16, 12, 16, 'iron', up=None)
for y in (3, 5, 7, 9):
    box(1, y, 0, 15, y+1, 1, ('iron', 1, 2))
for x in (1, 13):
    box(x, 4, 0, x+2, 5, 1, 'steel')
    box(x, 6, 0, x+2, 7, 1, 'steel')
    box(x, 8, 0, x+2, 9, 1, 'steel')
box(0, 12, 1, 16, 15, 16, 'steel', up=None)
knobs(12)
box(0, 15, 0, 16, 16, 16, 'iron', 'burner')
save('stove', 'iron')
feet('iron')
box(0, 2, 2, 16, 3, 16, 'celadon', 'iron')
box(0, 3, 15, 16, 12, 16, 'iron', north='grill')
for x in (0, 15):
    box(x, 3, 2, x+1, 12, 15, 'celadon')
    box(1 if x == 0 else 14, 4, 3, 2 if x == 0 else 15, 5, 15, 'steel')
box(2, 4, 3, 14, 5, 15, 'steel', 'grill')
box(0, 12, 1, 16, 15, 16, 'cream', 'iron')
knobs(12)
box(0, 15, 0, 16, 16, 16, 'celadon', 'steel')
for x in (5, 10):
    box(x, 13, 0, x+1, 14, 1, brass)
hinge = len(parts)
box(0, 2, 1, 16, 12, 2, 'iron', north=('glass', 0, 0))
box(2, 10, 0, 14, 11, 1, 'steel')
save('oven', 'celadon', hinge)
box(2, 0, 2, 14, 1, 14, 'iron', up=None)
box(1, 1, 1, 15, 7, 15, 'cream', up=None)
box(4, 2, 0, 12, 6, 1, 'celadon', north=('glass', 3, 1))
box(0, 7, 0, 16, 8, 16, 'iron', 'lining')
ring(8, 10, 'iron')
box(3, 10, 15, 13, 11, 16, 'steel')
hinge = len(parts)
box(1, 10, 1, 15, 11, 15, 'cream', 'cream', down='lining')
box(5, 11, 6, 11, 12, 10, 'iron', 'celadon')
box(10, 11, 12, 12, 12, 14, 'steel', 'grill')
save('rice_cooker', 'cream', hinge)

feet(wood)
box(1, 2, 1, 15, 8, 15, ('oak', 1, 2), up=None)
for x in (4, 10):
    box(x, 6, 0, x+2, 7, 1, brass)
box(0, 8, 0, 16, 9, 16, 'cream', 'drain')
ring(9, 12, 'cream')
box(1, 9, 13, 15, 12, 15, 'steel')
box(7, 12, 13, 9, 15, 15, 'steel')
box(7, 15, 9, 9, 16, 15, 'steel')
box(7, 14, 9, 9, 15, 10, 'iron')
for x in (4, 10):
    box(x, 12, 13, x+2, 13, 15, brass)
save('sink', 'cream')

box(1, 0, 2, 15, 1, 15, 'iron', up=None)
box(0, 1, 3, 16, 2, 16, 'cream')
box(0, 15, 3, 16, 16, 16, 'cream')
box(1, 2, 15, 15, 15, 16, 'steel')
for x in (0, 15):
    box(x, 2, 3, x+1, 15, 16, 'cream', north='celadon')
for y in (6, 10):
    box(1, y, 3, 15, y+1, 15, 'steel', 'cream')
    box(1, y, 2, 15, y+1, 3, 'celadon')
hinge = len(parts)
box(0, 1, 1, 16, 10, 2, 'celadon', south='cream')
box(0, 10, 1.25, 16, 11, 2, 'iron')
box(0, 11, 1, 16, 16, 2, 'celadon', south='cream')
for y, Y in ((4, 9), (12, 15)):
    box(2, y, 0, 3, Y, 1, 'steel')
box(10, 13, 0, 14, 14, 1, brass)
drawer = len(parts)
box(1, 2, 3, 15, 4, 4, 'steel', 'cream')
box(5, 3, 2.8, 11, 3.6, 3, 'iron')
for x in (1, 14):
    box(x, 2, 4, x+1, 4, 14, 'cream')
save('fridge', 'celadon', hinge, drawer)

for x in (1, 13):
    for z in (2, 12):
        box(x, 0, z, x+2, 16, z+2, 'oak')
for y in (1, 8, 15):
    box(0, y, 4, 16, y+1, 12, 'oak', 'maple')
    for z in (2, 12):
        box(3, y, z, 13, y+1, z+2, 'oak', 'maple')
for y in (2, 4, 6):
    box(4, y, 5, 12, y+1, 11, ('tools', 8, 11), 'cream')
    box(3, y+1, 4, 13, y+2, 12, 'cream')
for x, h, glaze in [(2, 3, 'clay'), (6, 4, 'celadon'), (10, 2, 'cream')]:
    box(x, 9, 6, x+3, 9+h, 10, glaze)
    box(x, 9+h, 7, x+3, 10+h, 9, wood)
save('rack', 'oak')

# Food processing: the same maple work surface, clay glaze and dark iron fittings.
def octagon(y, top, inset, side, cap):
    end = 16 - inset
    box(inset, y, inset+2, end, top, end-2, side, cap)
    for z in (inset, end-2):
        box(inset+2, y, z, end-2, top, z+2, side, cap)


box(0, 0, 1, 16, 3, 16, 'oak', 'maple')
box(5, 1, 0, 11, 2, 1, 'iron')
octagon(3, 7, 1, 'steel', 'lining')
octagon(7, 8, 2, 'iron', 'seasoned')
octagon(8, 12, 1, 'steel', 'lining')
box(6, 12, 6, 10, 13, 10, 'iron', 'seasoned')
box(11, 12, 7, 13, 16, 9, 'oak', 'maple')
save('mill', 'steel')

box(1, 0, 1, 15, 2, 15, 'oak', 'maple')
for x in (1, 13):
    box(x, 2, 6, x+2, 13, 10, 'oak')
box(1, 13, 6, 15, 15, 10, 'oak', 'maple')
box(3, 2, 3, 13, 7, 13, 'bamboo', 'basket')
box(4, 7, 4, 12, 8, 12, 'maple')
box(7, 8, 7, 9, 13, 9, 'iron')
box(4, 15, 7, 12, 16, 9, 'steel')
box(7, 2, 0, 9, 3, 3, 'steel', 'iron')
save('press', 'oak')

for y, top, inset, side in [(0, 1, 2, 'oak'), (1, 3, 1, 'iron'), (3, 10, 1, 'oak'),
                             (10, 12, 1, 'iron'), (12, 14, 1, 'oak'), (14, 15, 2, 'maple')]:
    octagon(y, top, inset, side, 'maple')
box(5, 15, 7, 11, 16, 9, 'oak')
box(7, 5, 0, 9, 7, 1, brass)
save('fermenter', 'oak')

box(1, 0, 1, 15, 4, 15, 'iron', 'burner', north='grill')
octagon(4, 12, 1, 'clay', 'clay')
octagon(12, 13, 1, 'cream', 'cream')
octagon(13, 14, 3, 'clay', 'clay')
box(6, 14, 6, 10, 16, 10, 'iron')
for x in (0, 15):
    box(x, 9, 6, x+1, 11, 10, 'steel')
save('batch_kettle', 'clay')

box(0, 0, 1, 16, 3, 16, 'iron', north='grill')
box(0, 3, 2, 16, 13, 16, 'clay')
box(2, 4, 1, 14, 12, 2, 'iron')
box(3, 5, 0, 11, 11, 1, 'glass')
box(12, 6, 0, 13, 10, 1, brass)
box(0, 13, 1, 16, 14, 16, 'iron')
box(6, 14, 9, 10, 16, 13, 'steel', 'seasoned')
save('smoke_oven', 'clay')

# Cross-grain rails, recessed panels and hand-planed highlights on the serving cupboard.
paint('walnut', '391e1c 512b20 663623 79462d 935935 ab7344 ca9359', """
5655455656554565
3333443433344443
2323333232323332
3432324333433334
2323423223221233
3323333443322334
2212233223212322
2323322322333233
3443344333344434
2333233423313323
2233322232222322
3334323334333323
2332332322332333
3323222333232332
2122212112212212
1110111101111011
""")
paint('vermilion', '421f22 702828 9b3830 bd4935 d76441 f99a65', metal)
# Thin bands behind the slotted stove front give an unambiguous power indication.
paint('ember', '8b2519 b43d1a dd511c f79127 ffb539 ffe693', metal)
for x in (4, 7, 10):
    box(x, 0, .875, x+2, .75, 1, 'ember')
piece('burner_light', parts, 'ember')
parts.clear()
used.clear()
box(1, 0, 2, 15, 1, 15, 'walnut')
box(0, 1, 2, 16, 2, 16, 'walnut')
box(0, 15, 1, 16, 16, 16, 'walnut', 'maple')
box(1, 2, 15, 15, 15, 16, 'oak')
for x in (0, 15):
    box(x, 2, 2, x+1, 15, 16, 'walnut')
for y in (6, 10):
    box(1, y, 2, 15, y+1, 15, 'walnut', 'maple')
hinge = len(parts)
for x in (0, 7, 14):
    box(x, 7, 1, x+2, 15, 2, 'walnut')
for x in (2, 9):
    for y in (7, 14):
        box(x, y, 1, x+5, y+1, 2, 'walnut')
    box(x, 8, 1.5, x+5, 14, 2, 'maple')
    box(x, 10, 1, x+5, 11, 1.5, 'walnut')
box(1, 10, 0, 2, 12, 1, brass)
drawer = len(parts)
box(1, 2, 1, 15, 6, 2, 'walnut')
box(5, 3, 0, 11, 4, 1, brass)
box(1, 2, 2, 15, 2.5, 14, 'maple')
for x in (1, 14):
    box(x, 2.5, 2, x+1, 5, 14, 'walnut')
save('cupboard', 'walnut', hinge, drawer)

# Die-cast mixer. The head hinges backwards to expose the full bowl for loading.
octagon(0, 1, 1, 'iron', 'seasoned')
octagon(1, 3, 1, 'vermilion', 'vermilion')
octagon(3, 4, 0, 'steel', 'lining')
ring(4, 8, 'steel', 3)
box(6, 8, 14, 10, 12, 16, 'vermilion')
box(5, 12, 14, 11, 13, 16, 'iron')
box(10, 9, 14, 11, 10, 15, brass)
hinge = len(parts)
box(5, 13, 4, 11, 15, 16, 'vermilion')
box(6, 15, 5, 10, 16, 15, 'vermilion')
box(6, 12, 5, 10, 13, 10, 'iron')
whisk = len(parts)
box(7.5, 7, 7, 8.5, 12, 8, 'steel')
for x in (6, 9):
    box(x, 6, 7, x+1, 10, 8, 'steel')
box(7, 6, 7, 9, 7, 8, 'steel')
save('mixer', 'vermilion', hinge, whisk)

# Hand-cranked rollers. The dough rests on the actual top of the steel feed bed.
box(0, 0, 1, 16, 2, 15, 'walnut', 'maple')
for x in (0, 14):
    box(x, 2, 2, x+2, 10, 14, 'celadon')
    box(x, 5, 1, x+2, 7, 2, 'iron', north=brass)
for y in (3, 7):
    box(2, y, 3, 14, y+3, 6, 'steel', 'lining')
box(2, 2, 11, 14, 10, 14, 'iron', 'steel')
box(2, 9, 6, 14, 10, 11, 'steel', 'lining')
for x in range(3, 14, 2):
    box(x, 6, 4, x+1, 7, 5, 'iron')
hinge = len(parts)
box(11, 4, 2, 13, 6, 3, 'steel')
box(11, 4, 1, 12, 9, 2, 'iron')
box(11, 8, -1, 12, 9, 1, wood)
save('pasta_machine', 'celadon', hinge)

# A brick firebox with a sliding draught shutter, grill bed and rear flue.
feet('iron')
box(0, 2, 1, 16, 9, 16, 'clay')
box(2, 3, 0, 14, 7, 1, 'iron', north=('burner', 2, 5))
box(0, 9, 0, 16, 10, 16, 'iron', 'grill')
box(5, 10, 15, 11, 14, 16, 'iron')
box(4, 14, 14, 12, 15, 16, 'steel', 'grill')
hinge = len(parts)
box(3, 3, -.5, 9, 7, 0, 'steel', north='grill')
box(7, 4, -1, 8, 6, -.5, brass)
save('smokehouse', 'clay', hinge)
