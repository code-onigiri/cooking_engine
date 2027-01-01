# uv run --with pillow utensil_art.py
import json
from pathlib import Path
from PIL import Image

root = Path(__file__).parent / 'src/main/resources/assets/cooking_engine'
for folder in ('textures/item', 'models/item'):
    (root / folder).mkdir(parents=True, exist_ok=True)

# Same maple, iron and fired red as the kitchen table; indigo underglaze.
colors = dict(zip('0123456789abcd', '35201c 482b21 603923 73462a 865432 9b653b b27b45 c78f52 d49f60 e6b976 f5d493 8f332a c84b37 ed7050'.split()))
colors.update(zip('ijklmnpqrstw', '364047 556067 869799 b0bec0 dae4da fff7df 915324 db9335 ffdb78 294564 40769a 88baba'.split()))


def texture(name, rows):
    rows = rows.split()
    assert len(rows) == 16 and all(len(row) == 16 for row in rows)
    image = Image.new('RGB', (16, 16))
    image.putdata([tuple(bytes.fromhex(colors[c])) for row in rows for c in row])
    image.save(root / f'textures/item/utensil_{name}.png')


# Brushed steel: broad blade and edge, wire, dark ferrule, brass.
texture('steel', '''
jkllmmnnmmlnikpq
kllmmnmmllmnjlpq
klmmnmllkklnkmpq
jlmmlkkklmmnklpr
kllkkkllmmnnjkpq
jkkkllmmnmmlikpq
jkllmmnnmmlnjlpq
klmmnnmmlklnkmpq
klmnmmllkllnklpr
jlmmlkkkllmnjkpq
kllkkkllmnnnikpq
jkkkllmmnmmnjlpq
jkllmmnmmllnkmpq
klmmnmllkklnklpr
jlmmlkkklmmnjkpq
kllkkkllmmnnikpq
''')
# Walnut scales, red lacquer, straight-grain beech, warm bamboo.
texture('wood', '''
246324bcdcb67986
356423bcdcb67986
355423bcccb57987
245324bcccb56897
246324bcdcb56897
356423bcdcb67896
355423bcdcb67986
245324bcccb67986
245324bcccb57987
356423bcdcb56897
356423bcdcb56897
245324bcdcb67896
245324bcccb67986
356423bcccb67986
355423bcdcb57987
245324bcdcb56897
''')
texture('maple', '''
6789876878898976
67899767899a9987
5678976788998976
5678875688899876
6789875688999a87
6789876788999976
6789876878898976
67899767899a9987
5678976788998976
5678875688899876
6789875688999a87
6789876788999976
6789876878898976
67899767899a9987
5678976788998976
5678875688899876
''')
# Glazed porcelain and silicone, grooved stoneware interior and earthen slip.
texture('kiln', '''
lmnnmmlmbcddccbb
mnnnnmnmbcddccbb
mnnmmnnmbcddcccb
lmnnnnmlbccdcdcb
sttwttstbccdcccb
wwttwwttbccdcccb
lmnnmmnmbcddcccb
mnnmmnnmbcddccbb
6878687868786878
6878687868786878
5767576757675767
5767576757675767
3423432434234324
4534543545345435
5645654565456545
3423432434234324
''')
# Wrapped handles with seated metal pins, and the slats and ties of a makisu.
texture('grip', '''
2343234378898976
2m4323m3899a9987
2453245367767765
2353234378899876
2m4323m389999a87
2343234367767765
1221122178898976
bcdcbcdc899a9987
bcdcbcdc67767765
bcdcbcdc78899876
bcdcbcdc89999a87
bcdcbcdc67767765
pqrrpqqp78898976
stwtstwt899a9987
lmnnlmmn67767765
stwtstwt78899876
''')

# Enamel dial, graduated china and a stitched hide panel at native item density.
texture('measure', '''
kkjkkjkktttttttt
kmmnmnmkwnmmnnml
jmnmnsmjmsstnnmm
knnncnnkmmnnmnlm
kmnccnmkmsstttmm
jmmnnmmjnnmmnmnl
kkjkkjkknsstnmmm
klmnmnlkmnnnmnmm
45665543bccccccb
58767765cdddcccb
57778875cdccdccb
57677775cccccccb
46777665ccccbccb
46666554bcccbccb
45655543bcccbbbb
34344333bbbbbbbb
''')

steel = ('steel', 1, 0)
wire = ('steel', 13, 0)
brass = ('steel', 14, 0)
wood = ('wood', 1, 0)
beech = ('maple', 1, 0)
red = ('wood', 7, 0)
china = ('kiln', 0, 0)
blue = ('kiln', 0, 4)
rubber = ('kiln', 8, 0)
clay = ('kiln', 0, 12)
groove = ('kiln', 0, 8)
parts = []


# Local +Y goes from the grip to the working end. +X is the cutting edge,
# +Z the open side of a spoon. Grip centre is (8, 3, 8).
def box(x, y, z, w, h, d, material, *, front=None, cap=None):
    faces = {}
    for side, a, b in [('south', w, h), ('north', w, h), ('east', d, h),
                       ('west', d, h), ('up', w, d), ('down', w, d)]:
        region = material
        if side in ('north', 'south') and front:
            region = front
        if side in ('up', 'down') and cap:
            region = cap
        name, u, v = region
        assert 0 <= u < u+a <= 16 and 0 <= v < v+b <= 16, (side, region, a, b)
        uv = [u+a, v, u, v+b] if side == 'north' else [u, v, u+a, v+b]
        faces[side] = {'uv': uv, 'texture': '#' + name}
    part = {'from': [x, y, z], 'to': [x+w, y+h, z+d], 'faces': faces}
    parts.append(part)


def shaft(y, h, width, material, **options):
    box(8-width/2, y, 8-width/2, width, h, width, material, **options)


def pose(rotation, translation, scale):
    return {'rotation': rotation, 'translation': translation, 'scale': [scale]*3}


def save(name, gui=(12, -23, -39), size=1.1, lift=0, grip=3):
    first = pose([0, -65, 0], [0, (8-grip)*.7, 0], .7)
    third = pose([0, -90, 0], [0, (8-grip)*.8, 0], .8)
    display = {'gui': pose(gui, [0, lift, 0], size),
               'fixed': pose([0, 180, 0], [0, 0, 0], .9),
               'ground': pose([0, 0, -45], [0, 3, 0], .5),
               'firstperson_righthand': first, 'thirdperson_righthand': third,
               'firstperson_lefthand': first, 'thirdperson_lefthand': third}
    if name in ('santoku', 'chef_knife', 'deba', 'cleaver', 'bread_knife', 'table_knife'):
        # Minecraft mirrors yaw and roll for the left hand. Keep the +X edge down
        # in both hands, and translate along the rotated shaft to pivot at the grip.
        display['firstperson_righthand'] = pose([-19, 141, -38], [-1.67, 2.17, -2.18], .7)
        display['firstperson_lefthand'] = pose([-19, -39, 38], [-1.67, 2.17, -2.18], .7)
        display['thirdperson_righthand'] = pose([0, 90, 0], [0, 4, 0], .8)
        display['thirdperson_lefthand'] = pose([0, -90, 0], [0, 4, 0], .8)
    used = sorted({face['texture'][1:] for part in parts for face in part['faces'].values()})
    textures = {key: 'cooking_engine:item/utensil_'+key for key in used}
    textures['particle'] = '#' + used[0]
    data = {'textures': textures, 'display': display, 'elements': parts}
    (root / f'models/item/{name}.json').write_text(json.dumps(data, separators=(',', ':'))+'\n')
    parts.clear()


def handle(material=wood, length=5):
    shaft(0, length, 2, material, front=('grip', 0, 0) if material == wood else material)
    shaft(length, 1, 2, steel)


# Edge-aligned UVs carry the highlight through the stepped tip.
def blade(x, y, width, height, thickness=1):
    box(x, y, 8-thickness/2, width, height, thickness, steel,
        front=('steel', 12-width, 16-y-height))


handle()
blade(7, 6, 4, 7)
blade(8, 13, 3, 1)
blade(9, 14, 2, 1)
save('santoku')

handle()
for y, h, w in [(6, 4, 4), (10, 3, 3), (13, 2, 2), (15, 1, 1)]:
    blade(7, y, w, h)
save('chef_knife')

handle(beech)
blade(6, 6, 5, 3, 1.5)
blade(6, 9, 4, 2, 1.5)
blade(6, 11, 3, 1)
blade(6, 12, 2, 1)
blade(6, 13, 1, 1)
save('deba', size=1.2)

handle(red)
blade(6, 6, 6, 7)
# Square hanging eye through the top corner.
blade(6, 13, 1, 1)
blade(8, 13, 4, 1)
blade(6, 14, 6, 1)
save('cleaver', size=1)

handle()
blade(7, 6, 2, 10)
for y in range(6, 16, 2):
    blade(9, y, .75, 1)
save('bread_knife')

handle(red, 6)
box(5, 7, 7.5, 6, 1, 1, steel)
for x in (4, 11):
    box(x, 7, 7.5, 1, 6, 1, steel)
box(5, 10, 7.5, 6, 1, 1, steel)
box(5, 12, 7.5, 6, 1, 1, ('steel', 6, 0))
save('peeler', size=1.13, lift=1)

for cooking in (True, False):
    length = 16 if cooking else 13
    for x in (6.5, 8.5):
        box(x, 0, 7.5, 1, 4, 1, beech if cooking else red)
        box(x, 4, 7.5, 1, 1, 1, red if cooking else brass)
        box(x, 5, 7.5, 1, length-8, 1, beech if cooking else wood)
        box(x+.15, length-3, 7.65, .7, 3, .7, beech)
    save('chopsticks_cook' if cooking else 'chopsticks', size=1.16 if cooking else 1.35, lift=0 if cooking else 1)

shaft(0, 9, 2, beech)
box(6, 9, 7.5, 4, 2, 1, beech)
box(5, 11, 7.5, 6, 4, 1, beech)
box(5, 15, 7.5, 4, 1, 1, ('wood', 11, 6))
save('wooden_spatula')

handle(red)
shaft(6, 1, 1, steel)
# Two intersecting wire loops, open between the wires.
for cross in (False, True):
    for x, y, w, h in [(7, 7, 2, 1), (6, 8, 1, 2), (9, 8, 1, 2),
                        (5, 10, 1, 4), (10, 10, 1, 4), (6, 14, 4, 1)]:
        if cross:
            box(7.7, y, x, .6, h, w, steel)
        else:
            box(x, y, 7.6, w, h, .8, steel)
save('whisk', gui=(18, -32, -35))

shaft(0, 9, 1.5, beech)
box(6, 9, 7, 4, 2, 2, rubber)
box(5, 11, 7, 5, 4, 2, rubber)
box(6, 15, 7, 4, 1, 2, rubber)
save('rubber_spatula')

for y in (0, 13):
    shaft(y, 3, 2, wood)
box(6, 3, 5, 4, 10, 6, beech)
for x in (5, 10):
    box(x, 3, 6, 1, 10, 4, beech)
save('rolling_pin', size=1)

for y in range(1, 15, 2):
    for x in (2, 8):
        box(x, y, 7.5, 6, 1.75, 1, ('grip', 8, 3*((x+y)//2 % 4)))
for x in (3, 7.5, 12):
    box(x, 1, 7.25, .75, 14, 1.5, ('grip', 1, 0))
save('sushi_mat', gui=(22, -23, -12), size=.91, grip=6)

# A hollow, fluted flower-shaped pastry cutter with a folded metal lip.
for x, y, w, h in [(6, 2, 4, 1), (6, 13, 4, 1), (2, 6, 1, 4), (13, 6, 1, 4),
                    (5, 3, 1, 3), (10, 3, 1, 3), (5, 10, 1, 3), (10, 10, 1, 3),
                    (3, 5, 2, 1), (11, 5, 2, 1), (3, 10, 2, 1), (11, 10, 2, 1)]:
    box(x, y, 6, w, h, 3, steel)
    box(x, y, 9, w, h, 1, ('steel', 5, 0))
save('cutter', gui=(20, -27, -10), size=1.02, grip=6)

# Broad grinding surface, low foot and flared double rim.
box(5, 3, 5, 6, 1, 6, clay, cap=china)
box(4, 4, 4, 8, 2, 8, clay, cap=('kiln', 0, 8))
for y, r, h in [(6, 5, 2), (8, 6, 2), (10, 7, 1)]:
    for side in (8-r, 7+r):
        box(9-r, y, side, 2*r-2, h, 1, clay, cap=groove)
        box(side, y, 9-r, 1, h, 2*r-2, clay, cap=('kiln', 0, 0))
    if y < 10:
        for x in (8-r, 7+r):
            for z in (8-r, 7+r):
                box(x, y, z, 1, h, 1, clay, cap=groove)
save('mortar', gui=(32, -35, 0), size=.82, lift=1, grip=6)

shaft(0, 7, 2, beech)
shaft(7, 4, 3, beech)
shaft(11, 3, 4, ('wood', 11, 4))
shaft(14, 1, 3, wood)
save('pestle', size=1.17)


def scoop(y, width, length, depth, material, rim):
    x = 8-width/2
    z = 8-depth
    box(x, y+1, z, width, length-2, 1, material)
    for edge in (x, x+width-1):
        box(edge, y+1, z+1, 1, length-2, depth, rim)
    for end in (y, y+length-1):
        box(x+1, end, z, width-2, 1, depth+1, rim)


for name, width, depth in [('small_ladle', 5, 2), ('ladle', 7, 3), ('large_ladle', 9, 4)]:
    handle()
    y = min(8, 16-width)
    shaft(6, y-6, 1, steel)
    scoop(y, width, width, depth, steel, ('steel', 4, 0))
    save(name, gui=(20, -28, -35), size=1)

box(6, 0, 7, 4, 1, 2, steel)
for x, outer in [(6, 5), (9, 10)]:
    box(x, 1, 7, 1, 6, 2, red)
    box(x, 7, 7.5, 1, 3, 1, steel)
    box(outer, 9, 7.5, 1, 3, 1, steel)
    box(outer, 12, 6.5, 1, 3, 3, steel)
    for y in (12, 14):
        box(x, y, 6.5, 1, 1, 3, steel)
save('tongs')

handle()
for x in (4, 11):
    box(x, 7, 7.5, 1, 7, 1, steel)
for y in (6, 14):
    box(5, y, 7.5, 6, 1, 1, steel)
for x in (6, 8, 10):
    box(x, 7, 7, .5, 7, .5, wire)
for y in (7, 9, 11, 13):
    box(5, y, 7.5, 6, .5, .5, ('steel', 4, 0))
save('strainer', gui=(15, -18, -34), size=1)

shaft(0, 7, 2, beech)
for y, w, h in [(7, 4, 1), (8, 6, 2), (10, 8, 3), (13, 6, 2), (15, 4, 1)]:
    box(8-w/2, y, 7.5, w, h, 1, ('maple', 8-w/2, 16-y-h))
save('rice_paddle', size=1)

shaft(1, 6, 2, steel)
shaft(7, 3, 1, steel)
box(5.5, 10, 7.5, 5, 1, 1, steel)
for x in (5.5, 7.5, 9.5):
    box(x, 11, 7.5, 1, 4, 1, wire)
save('fork', size=1.18)

shaft(1, 6, 2, steel)
blade(7, 7, 2, 2)
blade(7, 9, 3, 5)
blade(7, 14, 2, 1)
save('table_knife', size=1.21)

shaft(1, 4, 2, steel)
shaft(5, 4, 1, steel)
scoop(9, 5, 6, 1, steel, ('steel', 4, 0))
save('spoon', size=1.15)

shaft(1, 2, 2, blue)
shaft(3, 4, 2, china)
shaft(7, 1, 2, blue)
scoop(8, 6, 7, 2, china, china)
save('ramen_spoon', gui=(20, -30, -40), size=1.08)

handle()
shaft(6, 3, 1, steel)
box(5, 9, 7.5, 6, 1, 1, steel)
for x in (5, 7.5, 10):
    box(x, 10, 7.5, 1, 4, 1, steel)
box(5, 14, 7.5, 6, 2, 1, ('steel', 5, 0))
save('turner', size=1.03)

# Deep scoop with a short red grip and brass ferrule, distinct from cutlery.
shaft(1, 5, 2, red)
shaft(6, 1, 2, brass)
shaft(7, 2, 1, steel)
scoop(9, 6, 6, 2, steel, ('steel', 3, 0))
save('measuring_spoon', gui=(23, -33, -36), size=1.12)

# Open measuring jug: the graduations run down the front, away from the handle.
box(3, 3, 4, 8, 1, 8, china)
for z in (4, 11):
    box(3, 4, z, 8, 8, 1, china, front=('measure', 8, 0))
    box(3, 12, z, 8, 1, 1, blue)
for x in (3, 10):
    box(x, 4, 5, 1, 8, 6, china)
    box(x, 12, 5, 1, 1, 6, blue)
box(2, 12, 7, 1, 1, 2, blue)
for y in (5, 11):
    box(11, y, 7, 3, 1, 2, china)
box(13, 6, 7, 1, 5, 2, china)
save('measuring_cup', gui=(25, -28, 0), size=1.03, grip=8)

# Mechanical scale with a shallow steel weighing tray and analogue dial.
enamel = ('measure', 8, 8)
box(2, 1, 4, 12, 2, 8, steel)
box(4, 3, 5, 8, 7, 6, enamel)
for x in (3, 12):
    box(x, 3, 5, 1, 7, 6, enamel)
box(4, 3, 11, 8, 7, 1, steel, front=('measure', 0, 0))
box(6, 10, 6, 4, 2, 4, steel)
box(1, 12, 3, 14, 1, 10, steel)
for x in (1, 14):
    box(x, 13, 3, 1, 1, 10, steel)
for z in (3, 12):
    box(2, 13, z, 12, 1, 1, steel)
save('kitchen_scale', gui=(15, -21, 0), size=.96, grip=7)

# Leather mitten with a red binding, raised thumb and a linen cuff.
hide = ('measure', 0, 8)
box(5, 1, 6, 7, 2, 4, china)
box(5, 3, 6, 7, 1, 4, enamel)
box(5, 4, 6, 7, 8, 4, hide)
box(6, 12, 6, 5, 2, 4, hide)
box(3, 5, 7, 2, 4, 3, hide)
box(2, 8, 7, 1, 2, 3, hide)
box(3, 9, 7, 1, 1, 3, hide)
save('kitchen_glove', gui=(12, -20, -22), size=1.1, grip=6)
