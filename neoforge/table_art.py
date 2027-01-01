# uv run --with pillow table_art.py
from pathlib import Path
import json
from PIL import Image, ImageDraw

root = Path(__file__).parent / 'src/main/resources/assets/cooking_engine'
model = 'cooking_engine:block/kitchen_table'
colors = dict(zip('0123456789abcd', '35201c 482b21 603923 73462a 865432 9b653b b27b45 c78f52 d49f60 e6b976 f5d493 8f332a c84b37 ed7050'.split()))
colors.update(zip('ijklmnpqr', '364047 556067 869799 b0bec0 dae4da fff7df 915324 db9335 ffdb78'.split()))
images = {}


def texture(name, rows):
    image = Image.new('RGB', (16, 16))
    for y, row in enumerate(rows.split()):
        assert len(row) == 16
        for x, c in enumerate(row):
            image.putpixel((x, y), int.from_bytes(bytes.fromhex(colors[c]), 'little'))
    images[name] = image
    image.save(root / f'textures/block/table_{name}.png')


(root / 'textures/block').mkdir(parents=True, exist_ok=True)
# Pale butcher block with end caps and a darker edge below the work surface.
texture('maple', '''
6768888898888676
897a999999aa9789
9879988889999789
8878899989998788
9867777776777699
897999aaaa999798
9978999999888788
9879888889999789
8867777677777699
897a999999aaa798
8979998889999788
9878899999888799
9867777777776689
88799aa999999789
9978999999888789
6767888877888676
''')
# Separate horizontal bands for cap, drawer apron, shelf and legs.
texture('oak', '''
9788988899888879
6556665566556566
2111111111111122
3466655466655433
2355544355554322
1223322123322121
6555666556555566
3223322333322332
5344233445244335
4345234534245334
5344234534244334
5244234434254335
5245234534255335
5345234534245334
4234123423134224
2123122322123222
''')
# Fittings: tea towel, steel cleaver, pins, brass pulls, glazed crockery.
texture('tools', '''
nmmnlikijjijjjii
mllmliprrpjpqqpi
nmmnliqppqippppi
nmlnlijjjjijjjii
mllmlijjjjijjjii
cddccijjjjijjjii
nmmnlijklmnnmlki
bcccbijjklmmlkji
mmnmlmmnkkllkkji
nlkkkklmijmnnmji
nlmmmmkmnnmnmmnn
nlmmmmkmllklklkl
nlmmmmkmcbcccbcc
nlmmmmkmmnmmmnnm
nlkkkklnmlmlmlml
mmnnnmmmklllklll
''')

parts = []


def box(start, end, side, cap=('oak', 0, 0), **override):
    faces = {}
    for direction, axes in [('north', (0, 1)), ('south', (0, 1)), ('east', (2, 1)),
                            ('west', (2, 1)), ('up', (0, 2)), ('down', (0, 2))]:
        region = override.get(direction, cap if direction in ('up', 'down') else side)
        if not region:
            continue
        name, u, v = region
        w, h = (end[i] - start[i] for i in axes)
        assert 0 <= u < u+w <= 16 and 0 <= v < v+h <= 16
        face = {'uv': [u, v, u+w, v+h], 'texture': '#' + name}
        if direction == 'up' and end[1] == 16 or direction == 'down' and start[1] == 0:
            face['cullface'] = direction
        faces[direction] = face
    parts.append({'from': start, 'to': end, 'faces': faces})


# Corner posts split at the shelf. Drawer pulls on both working sides.
for x in (1, 12):
    for z in (1, 12):
        box([x, 0, z], [x+3, 2, z+3], ('oak', x, 14), up=None)
        box([x, 4, z], [x+3, 10, z+3], ('oak', x, 8), None)
box([1, 2, 1], [15, 4, 15], ('oak', 1, 6), ('maple', 1, 1))
box([1, 10, 1], [15, 14, 15], ('oak', 1, 2), up=None)
for x in (4, 10):
    for z in (0, 15):
        box([x, 11, z], [x+2, 12, z+1], ('tools', 7, 1), ('tools', 7, 2))
for y in (4, 6):
    box([5, y, 5], [11, y+1, 11], ('tools', 8, 11), None)
    box([4, y+1, 4], [12, y+2, 12], ('tools', 8, 10), ('tools', 0, 8))
# A folded cloth at one end and a cleaver hanging from the other.
box([0, 4, 5], [1, 13, 10], ('tools', 0, 0), ('tools', 0, 0))
box([15, 9, 7], [16, 13, 8], ('oak', 3, 8), up=('tools', 7, 1), down=None)
box([15, 5, 7], [16, 9, 10], ('tools', 10, 6), ('tools', 9, 6))
box([0, 14, 0], [16, 16, 16], ('oak', 0, 0), ('maple', 0, 0))


def save(folder, data):
    path = root / folder / 'kitchen_table.json'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False) + '\n')


save('blockstates', {'variants': {'facing=' + side: {'model': model, 'y': angle}
                               for side, angle in zip(('north', 'east', 'south', 'west'), (0, 90, 180, 270))}})
save('models/item', {'parent': model})
save('models/block', {'parent': 'minecraft:block/block', 'elements': parts,
                      'textures': {'particle': '#oak', **{n: 'cooking_engine:block/table_'+n for n in images}}})


# Project each visible texel, farthest faces first, for a two-sided preview.
preview = Image.new('RGB', (960, 620), '#292b31')
draw = ImageDraw.Draw(preview)
for sign, center in [(1, 240), (-1, 720)]:
    def project(x, y, z):
        x, z = sign*(x-8), sign*(z-8)
        return center + 15*x + 11*z, 310 - 8*x + 10*z - 17*(y-8)

    pixels = []
    for part in parts:
        a, b = part['from'], part['to']
        for face, shade in [('up', 1), ('south' if sign == 1 else 'north', .87),
                            ('west' if sign == 1 else 'east', .72)]:
            if face not in part['faces']:
                continue
            f = part['faces'][face]
            image = images[f['texture'][1:]]
            u, v, r, s = f['uv']
            def point(i, j):
                if face == 'up':
                    return a[0]+i, b[1], a[2]+j
                if face in ('north', 'south'):
                    return (a[0]+i if sign == 1 else b[0]-i), b[1]-j, (b if sign == 1 else a)[2]
                return (a if sign == 1 else b)[0], b[1]-j, (a[2]+i if sign == 1 else b[2]-i)

            for i in range(r-u):
                for j in range(s-v):
                    x, y, z = point(i+.5, j+.5)
                    quad = [project(*point(i+dx,j+dy)) for dx,dy in [(0,0),(1,0),(1,1),(0,1)]]
                    color = tuple(int(c*shade) for c in image.getpixel((u+i,v+j)))
                    pixels.append((sign*(z-x)+y, quad, color))
    for _, quad, color in sorted(pixels):
        draw.polygon(quad, color)
preview.save('/tmp/table137.png')
