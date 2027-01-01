"""16-pixel bucket overlays and UV sheets for the additional breeds. Run with Pillow."""
import json
from pathlib import Path
from PIL import Image, ImageDraw

assets = Path(__file__).parent / 'src/main/resources/assets/cooking_engine'


def recolor(source, colors):
    im = Image.open(assets / ('textures/entity/' + source + '.png')).convert('RGBA')
    palette = {bytes.fromhex(a): tuple(bytes.fromhex(b))+(255,) for a,b in colors.items()}
    im.putdata([palette.get(bytes(c[:3]), c) if c[3] else c for c in im.getdata()])
    return im


def save(im, name):
    im.save(assets / ('textures/entity/' + name + '.png'))
    if name.startswith('herd_'):
        (assets / ('models/item/' + name + '_spawn_egg.json')).write_text('{"parent":"minecraft:item/template_spawn_egg"}\n')


cow = recolor('herd_wagyu', {'392d29':'ab703e','493831':'c38b51','302625':'80512e',
    '504138':'dec49b','c58976':'624640','ad8269':'e6c391','81634d':'6a4234'})
d = ImageDraw.Draw(cow)
for x,y in [(4,9),(11,9),(34,21),(47,20),(55,24),(22,24)]:
    d.rectangle((x,y,x+2,y+2),'#85502f')
    d.line((x+1,y,x+2,y),'#965a32')
d.polygon([(9,6),(12,6),(11,10),(10,11),(9,9)],'#ecd3aa')
d.rectangle((28,26,60,28),'#e5bf8d')
d.rectangle((6,11,13,13),'#e2c499')
d.rectangle((7,12,12,14),'#503a33')
d.point([(8,13),(11,13)],'#231b19')
save(cow,'herd_jersey')

pig = recolor('herd_porker',{'3d3436':'e2a08b','2b2629':'985f5b','554344':'d88b79',
    'f7e3b9':'f5baa7','e9ad98':'e1807b','99584c':'763c41'})
d = ImageDraw.Draw(pig)
for x,y,r in [(5,8,3),(13,12,2),(24,9,3),(35,7,4),(52,9,4),(35,23,3),(49,24,4),(59,18,2),(5,24,2)]:
    d.ellipse((x-r,y-r,x+r,y+r),'#42373b')
    d.rectangle((x,y-r,x+r,y),'#503f40')
    d.rectangle((x-2,y,x,y+r),'#372f34')
d.rectangle((8,10,9,11),'#201a1e')
d.rectangle((13,10,14,11),'#201a1e')
d.point([(9,10),(14,10)],'#ffeace')
save(pig,'herd_spotted')

bird = recolor('herd_hen',{'a94d25':'a36032','7d321e':'623d32','d8893d':'236551',
    'f8c875':'f9e2ae','c73020':'b8322f','bf702a':'38685d','e89b36':'b78450'})
d=ImageDraw.Draw(bird)
d.rectangle((0,0,13,7),'#22584f')
d.line((0,7,13,7),'#f4e7cb')
for x in (2,7):
    d.rectangle((x-1,3,x+1,6),'#c94130')
    d.rectangle((x,4,x,5),'#181922')
    d.point((x,3),'#f6c362')
for y in (10,13,16,19):
    for x in range(y%2*2,24,4):
        d.line((x,y,x+1,y+1,x+2,y),'#633d2f')
        d.point((x+1,y),'#eab15b')
for x in range(24,38,3):
    d.line((x,13,x,17),'#4a413c')
    d.point((x,14),'#c5a77d')
save(bird,'herd_pheasant')

for species, colors in {
    'sea_sardine': ('285575','4884a1','7cb1b7','b2d3d7','eff4e5','6e979f','40637e'),
    'sea_bream': ('9f4854','d27365','ee987d','ffc493','ffeed7','ce635f','8a3e53'),
    'river_eel': ('363531','4f523b','68704f','989562','e1d099','856850','594936'),
}.items():
    im=recolor('river_trout',dict(zip(('344653','55766f','85a487','414457','f2efd8','e87d8b','aa4b69'),colors)))
    d=ImageDraw.Draw(im)
    for x in (0,10):
        d.line((x,9,x+6,9),'#'+colors[3])
        if species=='sea_sardine':
            d.point([(x+i,8) for i in (0,2,4,6)],'#1c3b57')
        if species=='sea_bream':
            d.point([(x+i,8+i%2) for i in (0,3,4,6)],'#96c8ce')
    if species=='river_eel':
        d.rectangle((20,0,31,2),(0,0,0,0))
    save(im,species)
    item=species+'_bucket'
    overlay=Image.new('RGBA',(16,16))
    d=ImageDraw.Draw(overlay)
    d.polygon([(9,3),(13,1),(12,3),(13,5),(9,4)],'#'+colors[0])
    d.ellipse((2,1,10,5),'#'+colors[1])
    d.line((3,4,9,4),'#'+colors[3])
    d.line((4,5,8,5),'#'+colors[4])
    d.point((3,3),'#191c2c')
    d.point((4,2),'#fff6d5')
    overlay.save(assets / ('textures/item/'+item+'.png'))
    (assets / ('models/item/'+item+'.json')).write_text(json.dumps({'parent':'minecraft:item/water_bucket',
        'textures':{'layer1':'cooking_engine:item/'+item}})+'\n')
