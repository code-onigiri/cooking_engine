"""Regenerate 16 px orchard art for Minecraft 1.21.1; needs Pillow."""
from pathlib import Path
import json
import random
from PIL import Image, ImageDraw

assets = Path(__file__).parent / 'src/main/resources/assets/cooking_engine'
# Mature skin, foliage, blossom, silhouette. Fruits are recessed inside the leaf block.
trees = {
    'lemon': ('f8da49', '527d39', 'f6ecdf', 'point'),
    'mandarin': ('fa9523', '437e36', 'faf3df', 'flat'),
    'apricot': ('f4a651', '649a42', 'fbe6de', 'round'),
    'cherry': ('ce2540', '6c9643', 'feb5c2', 'pair'),
    'plum': ('aac647', '548035', 'e780a1', 'round'),
    'pomegranate': ('b8363c', '517e47', 'f55e3c', 'crown'),
    'pear': ('c2c944', '7b9d37', 'f2f4dd', 'pear'),
    'avocado': ('4a6337', '3b7743', 'ebde91', 'pear'),
    'peach': ('f59270', '62913e', 'f38eac', 'split'),
    'orange': ('fa771e', '447134', 'fff1df', 'round'),
}


def emit(path, data):
    (assets / (path + '.json')).write_text(json.dumps(data, separators=(',', ':')) + '\n')


def tone(rgb, delta=0):
    return tuple(max(0, min(255, c + delta)) for c in bytes.fromhex(rgb)) + (255,)


def leaf(draw, x, y, color, delta, side):
    draw.line((x, y, x+side, y+1, x+side*2, y+1), tone(color, delta-24))
    draw.line((x, y-1, x+side*2, y), tone(color, delta))
    draw.point((x+side, y-1), tone(color, delta+17))


def growth(name, age, skin, foliage, flower, shape):
    rng = random.Random(name)
    image = Image.new('RGBA', (16, 16))
    d = ImageDraw.Draw(image)
    if age == -1:
        d.line((7, 15, 7, 10, 8, 8, 8, 4), '#613f28', 2)
        d.line((7, 14, 7, 10, 8, 8, 8, 5), '#97703d')
        for y, side in [(12, -1), (10, 1), (8, -1), (6, 1), (4, -1)]:
            x = 7 if y > 9 else 8
            d.line((x, y, x+side*3, y-3), '#755532')
            leaf(d, x+side, y-2, foliage, 3, side)
            leaf(d, x+side*3, y-3, foliage, rng.randrange(12, 39), side)
        leaf(d, 8, 3, foliage, 52, 1)
        d.point((8, 1), tone(flower))
        return image
    for _ in range(72):
        x, y = rng.randrange(16), rng.randrange(16)
        leaf(d, x, y, foliage, rng.randrange(-35, 32), rng.choice([-1, 1]))
    for i, (x, y) in enumerate(((4, 4), (12, 7), (5, 12))):
        if age == 0:
            continue
        d.line((x-1, y-3, x, y-1), '#624527')
        if age == 1:
            for dx, dy in ((0,-1), (1,0), (0,1), (-1,0)):
                d.point((x+dx, y+dy), tone(flower, -18*dy))
            d.point((x, y), '#e1a531')
        elif age == 2:
            d.rectangle((x-1, y-1, x+1, y+1), tone(foliage, -24))
            d.rectangle((x-1, y-1, x, y), '#b1c459')
        elif shape == 'pair':
            d.line((x-1, y, x, y-2, x+2, y), '#846643')
            for u, v in [(x-1, y), (x+2, y+1)]:
                d.rectangle((u-1, v, u, v+1), tone(skin))
                d.point((u-1, v), '#ff8594')
                d.point((u, v+2), tone(skin, -40))
        else:
            h = 1 if shape == 'flat' else 2
            d.ellipse((x-2, y-h, x+2, y+h), tone(skin, -45))
            d.ellipse((x-2, y-h, x+1, y+h-1), tone(skin))
            d.point((x-1, y-1), tone(skin, 49))
            if shape == 'pear':
                d.rectangle((x-1, y-3, x, y-1), tone(skin, 14))
            elif shape == 'split':
                d.line((x+1, y-1, x, y+1), tone(skin, -20))
            elif shape == 'point':
                d.point((x, y+3), tone(skin, -20))
            elif shape == 'crown':
                d.line((x-1, y-3, x, y-2, x+1, y-3), tone(skin, -17))
        leaf(d, x, y-3, foliage, 32, 1 if i != 1 else -1)
    return image


def orchard():
    for species, style in trees.items():
        loot = assets.parents[1] / 'data/cooking_engine/loot_table/blocks'
        for part in ('sapling', 'leaves'):
            name = species + '_' + part
            pool = {'rolls': 1, 'entries': [{'type':'minecraft:item', 'name': 'cooking_engine:' + species + '_sapling'}]}
            if part == 'leaves':
                pool['conditions'] = [{'condition':'minecraft:random_chance', 'chance':0.10}]
            (loot / (name+'.json')).write_text(json.dumps({'type':'minecraft:block', 'pools':[pool]},separators=(',',':'))+'\n')
        variants = {}
        for age in range(-1, 4):
            seed = age == -1
            name = species + ('_sapling' if seed else '_leaves_' + str(age))
            path = 'block/' + name
            texture = 'cooking_engine:' + path
            growth(species, age, *style).save(assets / ('textures/' + path + '.png'))
            emit('models/' + path, {'parent': 'minecraft:block/cross' if seed else 'minecraft:block/cube_all',
                    'render_type': 'minecraft:cutout_mipped', 'textures': {'cross' if seed else 'all': texture}})
            if seed:
                emit('models/item/' + name, {'parent': 'minecraft:item/generated', 'textures': {'layer0': texture}})
                emit('blockstates/' + name, {'variants': {'': {'model': texture}}})
            else:
                variants['age=' + str(age)] = {'model': texture}
        emit('blockstates/' + species + '_leaves', {'variants': variants})


if __name__ == '__main__':
    orchard()
