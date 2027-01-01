"""Run with uv run --with pillow python ingredient_art.py."""
import csv
import json
from pathlib import Path
from PIL import Image, ImageDraw
from process_recipes import tables

root = Path(__file__).resolve().parent
assets = root / 'src/main/resources/assets/cooking_engine'
with (root.parent / 'minecraft/survival.tsv').open(encoding='utf8') as f:
    rows = csv.reader(f, delimiter='\t')
    next(rows)
    ids = {key for row in rows for field in row[4:6]
           for key in field.split(',') if key}

# Each part is shaded independently, so adjoining lobes and overlapping leaves read at 1x.
art = {}
white, cream, gold, tan, wood = 'e9edf4','ffebbb','ffbb28','d99a52','945630'
green, lime, pine, red, orange = '56ad37','9ace43','29804b','f13834','ff881d'
pink, plum, ink, silver = 'ff9190','932d60','41415b','9fbacd'


def start(key):
    global image
    name = f'jp{key:05}' if isinstance(key,int) else key
    assert name in ids and name not in art, name
    image = art[name] = Image.new('RGBA',(16,16))


def shade(color, level):
    return tuple(max(0,min(255,int(v*level + (1-level)*bias)))
                 for v,bias in zip(bytes.fromhex(color), (5,-18,9)))


def part(c, coords, oval=False):
    mask = Image.new('1',image.size)
    d = ImageDraw.Draw(mask)
    (d.ellipse if oval else d.polygon)(coords,1)
    def lit(x,y):
        return 0<=x<16 and 0<=y<16 and mask.getpixel((x,y))
    for x in range(16):
        for y in range(16):
            if not lit(x,y):
                continue
            # Broad clusters of light and shadow, not a bevel around every shape.
            tone = (.72 if not lit(x,y+1) else .82 if not lit(x+2,y+1) else
                    1.10 if not lit(x-1,y-2) else .93 if not lit(x+3,y+2) else 1)
            image.putpixel((x,y), shade(c,tone))


def poly(c,*points):
    part(c,points)


def oval(c,x,y,r,s=None):
    s = r if s is None else s
    part(c,(x-r,y-s,x+r,y+s),True)


def line(c,*points,w=1):
    ImageDraw.Draw(image).line(points, '#'+c,w)


def dots(c,*points):
    ImageDraw.Draw(image).point(points,'#'+c)


def finish():
    # Read the finished silhouette, not the bounding boxes of overlapping parts.
    pixels = image.load()
    rim = {}
    for y in range(16):
        for x in range(16):
            r,g,b,a = pixels[x,y]
            if not a:
                continue
            mid = (r+2*g+b)//4
            color = tuple(min(244,(v*11+mid+6)//12) for v in (r,g,b))
            pixels[x,y] = color
            for dx,dy in ((0,-1),(-1,0),(1,0),(0,1)):
                u,v = x+dx,y+dy
                if not (0<=u<16 and 0<=v<16) or pixels[u,v][3]:
                    continue
                # Let light catch the shoulder, but keep a contact shadow below.
                if dx+dy<0 and x>0 and y>0 and x+y<15 and not pixels[x+dy,y+dx][3] and pixels[x-dy,y-dx][3]:
                    continue
                light = .72 if dy<0 else .65 if dx<0 else .57 if dx else .51
                rim[u,v] = tuple(round(c*light+t*(1-light)) for c,t in zip(color,(40,24,28)))
    for pos,color in rim.items():
        pixels[pos] = color


def crown(x=8,y=4):
    poly(green,x-4,y-1,x-1,y-1,x,y-3,x+1,y-1,x+4,y,x+1,y+1,x,y+2,x-1,y,x-3,y+1)


def stem(x=8,y=4):
    line(wood,x,y,x+1,y-3,w=2)
    poly(green,x,y-1,x-4,y-1,x-5,y-3,x-2,y-3)


for k,c,r,s in [('potato',tan,6,4),(2017,'f4c979',5,5),('egg','f6d39c',4,6),(12004,cream,5,6),
                (12020,'705340',5,6),(2010,'a5684a',5,5),(5011,'b9582a',6,5),(7016,'b17853',5,5)]:
    start(k)
    oval(c,8,8,r,s)
    if k==12020:
        oval('33494d',8,9,3)
    elif k==5011:
        poly(tan,3,10,12,10,11,13,5,13)
        poly(wood,6,4,8,1,10,4)
    elif k in (2010,7016):
        for y in [5,8,11]:
            line(wood,4,y,7,y+1,10,y+1)
        line(wood,8,3,9,1,w=2)
    elif k not in ('egg',12004):
        dots(wood,6,6,10,9,7,10,11,7)
    line(cream,5,7,6,5)
    finish()

# Fruit, onions and brassicas
for k,c,r,s in [('tomato',red,6,5),(6182,'df2819',5,5),(7176,'e42d3a',6,5),(7019,'abc949',5,5),
                (7027,orange,6,4),(7040,'ff9a14',6,5),(7041,'f57b20',5,5),(7007,'fa974a',5,5),
                (7184,'ffbe5a',6,5),(7081,'813d78',4,5),(7131,'eed754',5,5),(7155,'ffdb1f',6,4),
                (7134,'9fbc63',6,6),(7135,'75b64c',6,5),(7073,'c9244e',6,5),('onion','edb452',6,4),
                (6153,'f2cb80',5,5),(6156,plum,6,5),(6223,'f4e8cf',5,4),(6296,cream,6,4),
                (6061,'7dc845',6,6),(6312,lime,6,5),(6187,'b83a65',6,6),(6001,'6e9e38',5,6)]:
    start(k)
    if k in ('tomato',6182):
        poly(c,2,7,4,4,6,4,8,5,10,4,12,5,13,7,13,10,11,12,9,13,6,13,3,11,2,9)
        line('c43b29',10,6,12,7,12,9)
        line('f36343',4,8,6,6,7,6)
    else:
        oval(c,8,8,r,s)
    if k in ('tomato',6182,7073):
        if k==7073:
            poly(red,6,4,5,1,8,3,10,1,10,4)
        else:
            crown()
    elif k in ('onion',6153,6156,6223,6296):
        poly(c,3,7,7,4,6,1,8,2,9,4,13,7,12,11,9,13,5,12)
        oval(c,6,9,2,3)
        oval(c,9,9,2,4)
        line('a47345',7,3,6,1)
        dots(tan,7,13,8,13)
    elif k in (6061,6312,6187,6001):
        for x,y in [(6,6),(10,5),(4,9),(11,9),(8,11)]:
            oval(c,x,y,2 if k==6001 else 3,3)
            line(cream if k==6187 else 'c3e977',8,13,x,y)
    elif k in (7134,7135):
        for x in (5,8,11):
            line('d9e890',x,4,x-1,8,x+1,12)
        line(pine,5,1,11,1,w=2)
    elif k==7155:
        poly(c,1,8,4,6,4,10)
        poly(c,12,6,14,8,12,9)
    else:
        if k in (7176,7184,7007):
            oval(c,5,8,3,5)
            oval(c,10,8,3,5)
        stem()
        if k in (7027,7040,7041):
            dots('d96210',9,10,11,9,7,11,12,7)
    line('ffaf79' if k in ('tomato',6182) else 'fce6b2',4,7,5,6)
    finish()

for k,c in [(7006,green),(7091,'b9cf45'),(7012,red),(7097,gold),(6245,green),(6247,red),(6249,gold)]:
    start(k)
    if k==7012:
        poly(c,3,5,5,3,11,3,13,5,12,9,8,14,6,13,3,8)
        dots(cream,5,6,8,7,11,6,6,9,10,9,8,11)
        crown()
    elif k==7097:
        oval(c,8,9,5,5)
        for y in (6,9,12):
            for x in (5,8,11):
                line(wood,x-1,y,x,y+1,x+1,y)
        poly(pine,7,5,3,2,7,3,8,1,9,3,13,1,10,5)
    elif k in (7006,7091):
        oval(c,8,6,3,4)
        oval(c,8,10,5,4)
        if k==7006:
            oval('d3ee78',8,6,2,3)
            oval('d3ee78',8,10,4,3)
            oval(wood,8,10,2)
        else:
            stem()
    else:
        for x in (5,11,8):
            oval(c,x,8+(x==8),2,5)
        crown()
    finish()

for k,c in [(7070,'f34340'),(7071,'a3234a'),(7124,'5368ae'),(7146,'e32458'),(7178,'82439e'),(7037,'9da840'),(7038,'493849')]:
    start(k)
    if k in (7070,7071):
        line(pine,4,10,8,2,11,9,w=2)
        stem()
        oval(c,4,11,3)
        oval(c,11,9,3)
    elif k in (7037,7038):
        poly(pine,3,2,9,3,13,7,7,5)
        for x,y in [(5,8),(10,10)]:
            oval(c,x,y,3,4)
            line(ink,x,y-2,x+1,y-2)
    else:
        stem()
        for x,y in [(5,6),(11,6),(8,7),(5,9),(10,10),(7,12)]:
            oval(c,x,y,2)
            if k==7124:
                dots(ink,x,y,x+1,y)
    finish()

start(7077)
poly(green,1,10,8,2,14,10,12,13,4,13)
poly(cream,1,9,8,2,14,9,11,11,4,11)
poly(red,2,8,8,2,13,8,10,10,5,10)
dots(ink,5,7,8,5,8,8,11,8)
finish()
start(7107)
for x in (10,13):
    poly(gold,x-1,2,x,2,x+1,8,x-2,12,5,14,1,11,6,11,x-2,7)
    line(wood,x,2,x,1,w=2)
finish()
start(6048)
oval(pine,8,9,6,5)
oval(orange,8,7,6,5)
oval('be531b',8,7,3,2)
dots(cream,6,6,8,7,10,6,7,8)
finish()

# Long vegetables, shoots and roots
for k,c,r in [(6214,orange,3),(6132,white,3),(6322,'88c248',2),(6084,wood,1),(6405,'bc8050',2),
              (2023,tan,3),(2045,'aa3452',3),(6065,pine,2),(6116,green,3),(6205,'89bc2c',3),
              (6173,'4e945c',4),(6191,'663589',3),(6193,'54296b',4),(6032,green,2),(6149,tan,4),
              (6280,'ba4966',3),(6175,gold,3),(6007,'77b733',1),(6103,'e6ae55',2),(6317,'efcd91',4)]:
    start(k)
    a = 0 if k in (6214,6132,6032,6322) else r
    poly(c,1,13-a,10-r,5-r,11,4-r,11+r,5,10+r,5+r,3+a,14,2,14)
    if k in (6214,6132,6322):
        poly(green,10,5,9,1,11,1,11,3,14,1,13,4,14,5)
        line(lime,11,4,14,1)
    if k in (6191,6193,2045,6173,6103):
        oval(c,6,10,r,r)
        if k in (6191,6193):
            crown(10,4)
        if k==6103:
            oval(c,5,6,2,3)
            oval(c,11,10,3,2)
    elif k in (6149,6280,6175):
        if k==6175:
            for x in range(5,12,2):
                dots(cream,x,13-x,x+1,14-x,x+2,15-x)
        leaf = green if k==6175 else ('cf9552' if k==6149 else 'f09084')
        poly(leaf,1,13,1,5,5,10,10,9,5,14)
        poly(leaf,4,14,9,11,14,10,9,14)
    elif k==6317:
        oval(cream,6,9,5)
        for x,y in [(4,7),(7,6),(9,9),(7,12),(4,11),(6,9)]:
            oval(wood,x,y,1)
    elif k==6007:
        for x in (7,11):
            line(green,x-5,14,x+2,5,w=2)
            oval(pine,x+2,5,1,2)
    elif k in (6065,6116,6205,6032):
        line(lime,3,11,10,4)
        if k==6205:
            for x in range(3,12,2):
                oval(green,x,13-x,1)
                oval(lime,x+1,16-x,1)
    else:
        for x in [5,8,10]:
            line(wood if k!=6322 else pine,x,13-x,x+1,14-x)
    finish()

for k,c in [(6171,red),(6093,'54ba38'),(6406,pine),(6010,'558c34'),(6015,'72c440'),(6022,lime)]:
    start(k)
    poly(c,1,12,5,11,9,4,12,3,13,6,9,11,5,13,2,13)
    line(pine,11,4,13,1,w=2)
    if k in (6015,6022):
        for x,y in [(5,11),(8,9),(11,6)]:
            oval(c,x,y,2)
    else:
        line('ffd590' if k==6171 else lime,7,9,10,5)
        if k in (6010,6406):
            line(c,2,9,6,6,8,2,w=2)
    finish()

for k,c in [('chive',green),(6207,pine),('leek',pine),(6226,green), (6119,'88ba3c'),('kelp','456b2f'),(9039,'217855'),(6122,wood),(9038,'774938'),(9051,'343042')]:
    start(k)
    for x in (4,9,14):
        line(c,3,13,x,5,x-1,2,w=2)
        line(c,5,13,x+1,8,x,5)
        if k in ('kelp',9039):
            oval(c,x-1,4,1,3)
        elif k in (6122,9038,9051):
            oval(c,x-1,4,2)
            dots(ink,x-1,4)
        elif k==6119:
            oval(green,x-1,3,2)
    if k in ('leek',6226,6119):
        poly(white if k!=6119 else lime,1,12,7,6,10,8,5,14,2,14)
    elif k in ('chive',6207):
        line(gold,2,9,7,12,w=2)
    finish()

for i,(k,c) in enumerate([(6018,lime),(6034,'82b835'),(6052,'90bd30'),(6080,'438e39'),(6086,green),
        (6095,pine),(6160,'43904c'),(6233,'adce54'),(6237,'488045'),(6238,'64bb46'),(6239,'379938'),
        (6267,'27843a'),(6314,'90d23d'),(6316,'73b735'),(6319,'6ca130'),(6385,'44b744'),
        (6243,'639e3b'),(6038,green),(6054,cream)]):
    start(k)
    for x,y in [(4,6+i%3),(8,4),(12,6-i%2)]:
        r = 1 if k in (6239,6385,6319,6038,6243) else 2
        if k in (6018,6314,6080):
            x += (8-x)//3
            y += 1
            r = 3
        if k in (6086,6267,6316):
            x += (8-x)//2
            y -= 1
        line(green,x,y,7,14,w=2)
        if k in (6080,6385,6239,6018,6314):
            for dx,dy in [(-1,0),(0,-2),(1,1)]:
                oval(c,x+dx,y+dy,1)
        oval(c,x,y,r,3 if k in (6086,6267,6316) else 2+i%2)
        if k in (6319,6052,6080,6239):
            for side in (-1,1):
                oval(c,x+side,y+3,1)
        line(lime if k not in (6160,6233,6237,6054) else cream,x,y,8,13,w=2 if k in (6160,6233,6237) else 1)
    if k in (6243,6038):
        oval('ae204a' if k==6243 else white,7,10,5,4)
    elif k==6095:
        poly(c,3,10,4,5,12,1,13,8,8,13)
        line(lime,2,14,11,4)
        line(lime,6,6,6,10,10,10)
    elif k==6054:
        oval(cream,8,7,5,4)
        poly(green,2,8,8,12,14,8,10,14,6,14)
    elif k in (6160,6237,6233):
        poly(cream if k!=6160 else 'bcde8a',3,8,7,11,8,6,9,11,13,8,10,14,6,14)
    finish()

# Liquids: narrow-neck flasks, milk jugs and squat syrup jars
saltern = {'seawater', 'brine', 'nigari'}
ids.update(saltern)
for k,c,cap in [('water','479cef',silver),('milk',white,'5797ba'),(13003,cream,red),(13052,'f7f5d8',green),
                ('seawater','238ec2','ac7840'),('brine','72b8b3','69524b'),('nigari','c5ce9c','7a8753'),
                ('oil',gold,wood),(14001,'ccbd30',pine),(3022,'ef9e12',gold),(3023,'b85719',red),
                (7079,'bbcd47',pine),(7145,'d7ef77',lime),('sour','ffefba',tan),('vanilla','623123',cream)]:
    start(k)
    r = 4 if k in (3022,3023) else 3 if k in ('milk',13003,13052) else 2
    b = 5 if k in (3022,3023,'water','seawater') else 3 if k=='nigari' else 4
    poly(silver,8-r,2,8+r,2,8+r,5,9+b,8,8+b,13,7+b,14,9-b,14,8-b,13,7-b,8,8-r,5)
    poly(c,8-b,8,8+b,8,7+b,13,9-b,13)
    poly(cap,8-r,1,8+r,1,8+r,3,8-r,3)
    line('d7e8e6',9-b,10,9-b,8,10-b,7)
    if k in ('oil',14001):
        line('d6942b',6,12,10,12,11,10)
        line('f1ce69',7,9,10,8)
        dots(cream,6,9,7,8)
        line('bd8951',6,2,9,2)
    if k=='seawater':
        line('89edeb',5,9,7,9,8,8,10,8,11,9,12,9)
        dots('d8fcfa',7,11,9,10)
    elif k=='brine':
        line('c5dbd3',5,12,10,12)
        dots('f1f4ef',6,11,8,12,10,10,11,11,7,10)
    elif k=='nigari':
        poly(cream,6,9,10,9,10,12,6,12)
        dots(pine,8,10,7,11,8,11)
    elif k not in ('oil','water',14001):
        line(cap,7,10,9,10,w=2)
    finish()

start(16045)
oval(cream,12,8,2,3)
oval(wood,12,8,1)
poly(white,2,5,11,5,10,12,8,13,5,13,3,12)
oval('592c22',7,5,5,2)
line(silver,6,3,5,1)
finish()

# Ground spices in bowls, loose powders, cereal grains
for i,(k,c) in enumerate([('sugar','ffefdf'),('salt',white),('cocoa','904b30'),('citric','fffdba'),
        ('msg','d8efeb'),('caffeine','e8dbec'),(17084,'fffaf0'),(2029,'ece2cf'),(1122,'bfad93'),
        (1132,'ffbd4b'),(1133,'ffc02a'),(1134,'ffdd73'),(1143,'c2926f'),(1004,'e3bc86'),
        (1005,'d6b085'),(1006,'ebd09a'),(1080,'d29e66'),(1151,white),(1126,'a78258'),(1138,'f7eac7'),
        (5015,ink),(5017,'e5bc80'),(17055,'a25a36'),(17061,'f39411'),(17062,'64312c'),(17063,'473839'),
        (17064,'e8ccad'),(17066,'859037'),(17067,'be5c28'),(17070,'799057'),(17071,'566630'),(17074,'884627')]):
    start(k)
    bowl = i>=22 or k in (1004,17084,'caffeine','msg','citric')
    if bowl:
        poly(wood,1,8,14,8,13,11,10,14,5,14,2,11)
        oval(tan,8,8,6,2)
    y = 8 if bowl else 12
    poly(c,2,y,4,y-3,6,y-3,8,y-6-i%2,10,y-5,11,y-3,13,y-2,14,y,10,y+1,5,y+1)
    for x in (4,7,10,12):
        t = y-(x+i)%3
        dots('fff4cb' if i<20 else tan,x,t)
        if 9<=i<22:
            oval(c,x,t,1,1 if i%2 else 0)
            oval(c,x-2,y+1,1)
    if not bowl:
        dots(c,1,13,5,14,13,14)
    if k in ('salt','sugar','citric'):
        oval(c,9,6,2,2 if k=='sugar' else 3)
    finish()

for k,c in [(1012,gold),(1014,'d78b21'),(16036,pine)]:
    start(k)
    for x in (5,9,13):
        line(tan if k!=16036 else pine,3,14,x,2,w=2)
        for j in range(3):
            oval(c,x-j,3+j*2,1,2 if k==1014 else 1)
    line(wood,3,9,8,12,w=2)
    finish()

for i,(k,c) in enumerate([(4001,'ae3341'),(4007,'ce6c55'),(4012,'76af36'),(4017,'ead7a0'),(4019,'a48c5d'),
        (4023,'edbd66'),(4065,'ebb277'),(4068,'b7496d'),(4070,cream),(4071,'839e38'),(4073,'e37735'),
        (5001,'bf6c31'),(5014,'b77d39'),(5026,'9faf29'),(5030,'9c4b24'),(5033,cream),(5034,tan),(5043,'f1d5a3'),
        (6024,'80c92e'),(6025,'62aa55'),(6124,'90cf59')]):
    start(k)
    for x,y in [(5,5),(11,7),(6,11)]:
        r = 1 if k in (4071,4073,5033) else 2
        s = 3 if k in (5001,5030,5026,5034) else 2
        if k==5026:
            oval(cream,x,y,3,4)
        if k in (4001,4007,4017,4019,4068,4070,6124,5034,5014):
            oval(c,x-1,y-1,2)
            oval(c,x+1,y,2)
        else:
            oval(c,x,y,r,s)
        if k in (5014,5030,5001,5034):
            line(wood,x,y-2,x-1,y,x,y+1)
        elif k not in (4012,6024,6025):
            line(ink if k in (4017,4019,4068,6124) else cream,x-1,y,x,y)
        if k in (4068,6025,5034):
            dots(cream if k==6025 else wood,x+1,y+1,x,y-1)
    finish()

for k,c in [(8042,'8e5129'),(8039,'99532f'),(8031,cream),(8059,'ab7347'),(8001,white),(8016,'d0a064'),(8020,'cd6624'),(8006,'583535')]:
    start(k)
    if k==8006:
        for x,y in [(5,5),(11,7),(6,10)]:
            oval(c,x,y,3,4)
            oval('38202a',x,y,2)
    else:
        count = 5 if k==8001 else 3 if k in (8016,8020) else 1
        for n in range(count):
            x = 8 + (2*n-count+1)*(2 if count==3 else 1)
            y = 5+n%2*3
            r = 5 if count==1 else 1 if count==5 else 2
            if count==5:
                line(cream,x,y,7+n//2,14)
            else:
                poly(cream,x-r//2,y,x+1,y,10,13,6,14)
            oval(c,x,y,r,4 if k in (8031,8059) else min(3,r))
            if k in (8042,8039):
                line(tan,x-2,y-2,x+2,y+1)
                if k==8042:
                    line(cream,x-2,y+1,x+2,y-2)
    finish()

for k,c in [(2003,'a69a94'),(9003,'38433b'),('cocoaButter','f3d27b'),(3001,'834728'),(11198,'ecc88d')]:
    start(k)
    for x,y in ([(5,8),(10,10)] if k in ('cocoaButter',3001) else [(7,9)]):
        r = 4 if k in ('cocoaButter',3001) else 6
        poly(c,x-r,y-2,x+1,y-5,x+r,y-2,x+r,y+2,x-1,y+5,x-r,y+2)
        poly(c,x-r,y-2,x+1,y-5,x+r,y-2,x-1,y+1)
        if k in (2003,9003):
            dots(ink if k==2003 else '658254',4,7,7,5,10,7,8,10,4,11,11,9)
    finish()

for k,c in [(2005,white),(9026,'e8d9ab'),(11099,pink),(11170,'e5be9b'),(11094,'d8c1a4')]:
    start(k)
    for x in (4,8,12):
        oval(c,x,8,2,4)
        line(wood if k!=2005 else silver,x,6,x,10)
        if k in (11099,11170):
            oval(c,x,6,2)
            dots(plum,x,6)
    finish()

# Cuts: fat caps, rib stripes, tenderloins, lean steaks, poultry and shanks
for k,c,cut in [('beef','cd3336','round'),('lean','d83645','lean'),('sirloin','d9343e','cap'),('ribs','cd2638','rib'),
        (11015,'eb5258','marble'),(11020,'e64c51','haunch'),(11029,'e93e43','round'),(11046,'ad2837','rib'),
        (11072,'bf303a','cap'),(11073,'b92633','lean'),(11077,'bf2638','haunch'),(11086,'ff6f65','marble'),
        (11088,'f8736e','haunch'),('pork','fc777c','cap'),('belly','fa6365','rib'),('ham','e77078','haunch'),
        (11123,'f68993','cap'),(11127,'ee5a71','lean'),(11129,'ef8286','rib'),(11130,'ff8385','haunch'),
        (11131,'e96672','round'),(11154,'f36d70','haunch'),(11166,'972641','liver'),(11199,'a92a41','cap'),
        (11200,'952939','leg'),(11201,'e95c66','round'),(11202,'e34354','cap'),(11203,'e04a57','leg'),
        (11246,'dc3c55','lean'),(11204,'ab1f38','lean'),(11003,'e47372','leg'),(11001,'992438','rib'),
        ('chicken','f69984','breast'),('breastSkin','ffa58d','skin'),('thigh','fa826b','leg'),
        (11205,'c44747','skin'),(11206,'df6554','skin'),(11210,'f18d80','breast'),(11215,'dd6553','leg'),
        (11207,'d97468','pair'),(11240,'d57872','breast'),(11209,'bd5149','breast'),
        (11218,'ffb796','wing'),(11219,'f6a186','skin'),(11221,'ff9878','leg'),(11236,'fde3bf','wing'),(11242,'f9ae99','pair')]:
    start(k)
    if cut in ('leg','pair'):
        for x in ([5,10] if cut=='pair' else [8]):
            line(cream,x,7,x-4,13,w=2)
            oval(cream,x-4,13,1)
            oval(c,x+1,6,3 if cut=='pair' else 5,5)
            oval(c,x-1,9,2)
            line(pink,x-2,6,x,4)
    elif cut=='wing':
        poly(c,1,10,3,6,8,3,14,5,13,7,8,7,6,12,2,13)
        line(cream,3,9,7,5,12,6)
    elif cut=='rib':
        poly(c,1,8,10,2,14,4,14,9,5,14,1,12)
        for y in (9,12):
            line(cream,2,y,5,y+1,13,y-4,w=2)
    elif cut in ('breast','skin','liver'):
        poly(c,1,13,4,6,8,2,12,2,14,5,12,10,7,13)
        oval(c,9,7,4)
        if cut=='skin':
            line(cream,3,9,7,4,11,3,13,5,w=2)
            dots(cream,7,7,10,6,11,8)
        else:
            line(pink,4,10,7,6)
    else:
        if cut in ('round','haunch'):
            oval(c,8,8,6,5)
            oval(c,8,7,5,4)
            if cut=='haunch':
                oval(c,5,10,4,3)
                line(cream,5,8,7,6,10,6)
        else:
            poly(c,1,9,4,5,10,2,13,3,14,7,12,10,5,13,2,12)
            if cut!='lean':
                line(cream,2,8,5,5,10,3,12,3,w=2)
            if cut=='marble':
                for x in (5,8,11):
                    line(cream,x,12-x//2,x+1,10-x//2,x,8-x//2)
        line(pink,5,10,9,9,11,7)
        dots(pink,6,7,7,6,11,5)
    finish()

# Fish with forked tails, lateral lines and species markings
for k,c,fin,depth in [(10003,'668e99',gold,3),(10391,'73a2ae',tan,2),(10044,'62869c',silver,1),
        (10047,'547da3',silver,2),(10086,'264a78',ink,3),(10119,'bc8051',orange,4),
        (10021,'8f9952',gold,2),(10065,'525c59','ce6c36',3),(10148,'538578',pink,3),(10275,'647683',tan,2),
        (10146,'5c997b',pink,3),(10154,'3e7991',pine,3),(10404,'406489',silver,3),(10158,'277589',ink,3),
        (10171,'468a96',lime,2),(10173,'435685',gold,1),(10188,'719894',silver,3),
        (10192,'f06d64',red,4),(10193,'e58276',orange,4),(10199,'a28b65',wood,3),
        (10238,'8c9386',ink,4),(10241,'3a7d8d',gold,3),(10246,'a7865b',tan,3),
        (10252,'304b72',gold,4),(10253,'264569',ink,4),(10450,'284675',silver,4),
        (10255,'486091',silver,4),(10272,'939997',silver,2),(10085,'345976',silver,2)]:
    start(k)
    d = depth
    poly(fin,9,5,10,1,14,1,12,3,14,6,11,5)
    poly(fin,4,8-d,5,5-d,9,6-d,9,7)
    poly(c,1,11,5-d,8-d,10,4,12,5,10+d,8,6,10+d,2,13)
    line('d9e5dd',3,12,6,9+d,11,6,w=2 if d>=3 else 1)
    line(fin if k in (10146,10241,10003) else silver,4,10,10,5)
    if k in (10154,10158,10404,10246):
        for x in range(4,10,2):
            line(ink,x,9-x//2,x+1,10-x//2)
    if k in (10047,10404,10146,10192,10171):
        dots(ink,6,9,8,8,10,7)
    if k==10021:
        line(gold,4,9,6,8,w=2)
    if k==10065:
        dots('ffe1a2',4,6,5,8,6,5,7,7,8,4,9,6,10,8)
    if k==10148:
        line('f67e87',4,10,10,5,w=2)
        dots(ink,5,6,7,4,8,6,11,5)
    if k==10275:
        for x,y in ((5,8),(7,7),(9,6)):
            line('303c56',x-1,y-1,x,y+1)
    if k==10085:
        line(ink,4,11,0,15)
    if k==10255:
        line(ink,5,10,12,9,w=2)
    oval(cream,3,10,1)
    dots('191933',3,10)
    finish()

for k,c in [(10134,'f36f46'),(10144,'ff8d61'),(10205,'f6dfc2')]:
    start(k)
    poly(ink,1,10,10,3,14,6,14,9,7,14,1,13)
    poly(c,1,9,9,2,13,4,14,7,7,12,1,11)
    for x in (4,7,10):
        line(cream,x,11-x//2,x+2,11-x//2,x+3,13-x//2)
    finish()

for k,c in [(10100,'aa7d54'),(10234,'886348')]:
    start(k)
    poly(c,1,11,4,4,11,3,14,1,14,6,12,6,10,12,3,14)
    line(tan,4,11,10,5)
    dots(cream,7,6,8,10,10,8,4,9,6,10)
    dots(ink,4,10,6,11)
    finish()

for k,c in [(10067,'695c54'),(10396,'c5d6de')]:
    start(k)
    for y in ([5] if k==10067 else [3,7,11]):
        line(c,1,y+2,5,y-1,10,y+2,14,y-1,w=3 if k==10067 else 2)
        oval(c,3,y+2,2 if k==10067 else 1)
        dots(ink,2,y+2)
    finish()

start(10169)
poly(tan,1,13,6,7,12,1,11,9,14,13)
for x in (4,7,10):
    line(cream,x,12,x+1,9)
finish()

for k,c in [(10281,'ac8f75'),(10427,'56958a'),(10291,'a46739'),(10292,'84929a'),(10297,ink),(10306,'e2c5a7'),(10313,cream)]:
    start(k)
    oval(c,8,8,6,5)
    if k in (10292,10427,10313):
        oval(cream,8,8,5,4)
        oval('cfaa7b' if k!=10313 else 'f6c49b',8,8,4,3)
        line(white,5,7,7,6)
    elif k==10291:
        line(cream,4,10,4,6,8,4,11,7,10,10,7,10,7,7,8,7)
        line(tan,3,11,1,7)
    else:
        for x in (4,7,10,12):
            line(tan if k!=10297 else silver,x,5,7,12)
    finish()

for k,c in [(10321,'f48759'),(10327,'efa07f'),(10328,'dd937f'),(10329,'816553'),(10415,'dda890'),(10467,'fb5744')]:
    start(k)
    poly(c,1,5,6,2,11,2,14,5,14,10,10,13,7,12,10,9,10,6,5,8)
    poly(c,9,12,4,10,6,13,3,14,9,14)
    for x,y in [(7,3),(10,3),(12,6),(12,9)]:
        line(ink if k==10329 else cream,x,y,x-1,y+2)
    line(c,5,6,2,9,1,8)
    if k in (10321,10329):
        line(ink if k==10329 else red,9,3,8,6)
        line(ink if k==10329 else red,13,8,11,8)
    if k in (10415,10328):
        line(c,3,4,2,2,5,1)
    dots('232134',4,5)
    finish()

for k,c in [(10345,'df9696'),(10352,'f4c6ad'),(10361,'b03751'),(10335,'e34b29')]:
    start(k)
    for x in (2,5,10,13):
        line(c,8,7,x,11,x-1,14,w=2)
    if k==10335:
        for x in (3,12):
            oval(c,x,5,2,3)
            line(ink,x,2,x,4)
        oval(c,8,8,5,3)
    elif k==10361:
        oval(c,8,6,5,5)
    else:
        poly(c,8,1,13,6,11,6,11,10,5,10,5,6,3,6)
        line(white,6,5,7,4)
    dots(ink,6,8,10,8)
    finish()

# Processed foods. The rim peeks out behind the food for dry servings.
def dish(c, rim='7eafcf'):
    poly(rim,1,8,14,8,13,11,10,14,5,14,2,11)
    oval(white,8,8,6,2)
    oval(c,8,8,5,1)
    line(cream,4,11,6,12)


def steam():
    line(white,5,5,4,3,5,1)
    line(white,10,4,11,2)


for k,c,rim in [('rice','fefbee','4b8cb2'),(1088,white,'ce5932'),(1154,'fffcdf',pine),(1170,'e5bd84',wood),
                ('grain','fef6df',tan),(1083,'fff2dc',plum),(1116,'f8e9cf',green),(1161,'c48759',cream),
                ('crumb','e6a75c',wood),(1079,'ffd489',tan),(4051,'fae5b5',gold),(5018,'d9984b',ink),
                (17083,'c58c57',red),(6365,'efc15a',green),(6367,white,green)]:
    start(k)
    if k in ('rice',1088,1154,1170,4051,6365,6367):
        dish(c,rim)
        oval(c,8,7,5,3)
        dots(c,5,5,6,4,7,4,11,5,12,6)
        dots('d8c8a8',4,8,7,7,10,6,11,9)
        if k in ('rice',1088,1170):
            steam()
    else:
        poly(c,1,11,4,7,6,6,8,4,11,6,14,11,11,13,4,13)
        oval(c,3,13,1)
        oval(c,13,13,1)
    for x,y in [(4,8),(6,6),(8,8),(9,5),(11,7),(6,9),(10,9)]:
        line(rim if k in (1170,5018,1116) else 'fffef2',x,y,x+1,y)
        if k not in ('rice',1088,1154,1170,4051,6365,6367):
            dots(rim,x,y+3)
    finish()

# Folded flour sacks: wheat ears, rice grains or starch dots printed on the front.
for k,c,band in [('flour',cream,red),(1015,'faf2d4',plum),('wheat','edcf96',wood),('starch',white,silver),
                 (1018,'f3e2bb','477397'),('semolina','f6cb72',pine),('kansui','d4eee7','337684'),
                 (1158,'fffaee',green),(1114,cream,pine),(1120,white,'cc5178'),(1121,'ffd9b5',red),
                 (2033,'f7dfe3',plum),(2035,'fff2aa',gold),(3003,white,'e15c86'),(3011,'fff8ff','74bdde'),
                 (4030,'eeb158',wood),(13050,'fff4bf',silver)]:
    start(k)
    poly(c,4,1,7,2,11,1,10,4,13,8,14,13,12,14,3,14,2,12,3,7,5,4)
    line(band,5,4,10,4)
    if k in ('flour',1015,1018,'wheat'):
        line(band,6,12,10,7)
        dots(band,6,10,8,8,8,11,10,9)
    elif k=='semolina':
        line(band,5,12,11,12)
        dots(wood,5,10,7,8,7,11,9,10,10,7,11,9)
    elif k=='kansui':
        line(band,5,8,10,8)
        line(band,6,10,11,10)
        dots(band,5,9,11,7,6,11,10,11)
    elif k in (1158,1114,1120,1121):
        for x,y in [(5,10),(8,8),(9,11)]:
            line(band,x,y,x+1,y-1)
    else:
        line(band,3,11,12,11,w=2)
        dots(band,6,8,8,7,10,8)
    finish()

for k,c in [('loaf','dd8b3c'),(1026,'efaa56'),(1031,'e59b38'),(1032,'8d4e2b'),(1034,'dc7c20'),
            (1213,'f2a548'),(1036,'d9ac72'),(1148,'ce7222'),(1076,'f2d59e'),(1074,'ffeed1'),
            (1075,'f6dfc1'),(1179,'ffebbf'),(1117,'fff9ee'),('sponge','ffa839'),(15051,'edbe6a'),
            (15058,'ae5a27'),(15094,'ffce79'),(15102,'ffd344'),(15113,'fff5f5')]:
    start(k)
    if k in ('loaf',1026):
        poly(c,2,6,6,2,13,3,14,10,9,14,2,13)
        for x in (10,7,5):
            oval(c,x,6,4,3)
        poly(cream,2,6,4,5,8,5,9,7,9,12,3,12)
        dots(tan,4,7,7,9,5,11)
        if k==1026:
            line(wood,10,6,10,12)
    elif k in (1031,1032,1034):
        if k==1031:
            poly(c,1,12,9,2,13,1,14,4,6,13,2,14)
            for x in (4,7,10):
                line(cream,x,13-x,x+2,14-x)
        else:
            oval(c,8,8,6,4)
            for x in (5,8,11):
                line(tan if k==1032 else cream,x,5,x-1,7,x,8)
    elif k in (1213,1036,1148,1076,1074,15051,15058):
        oval(c,8,9,6,4)
        oval(c,8,7,6,5 if k==1213 else 4)
        if k==1148:
            oval(wood,8,7,2)
        elif k in (1213,15051,15058):
            dots(cream if k==1213 else wood,4,6,7,4,7,7,10,5,12,7,9,9)
            if k==15058:
                poly(ink,5,9,10,9,10,13,5,13)
        elif k==1036:
            line(cream,2,8,6,9,12,9)
        elif k==1076:
            oval(cream,8,7,4,2)
        else:
            oval(c,8,6,6,3)
    elif k in (15113,15102):
        for x,y in [(5,6),(11,6),(7,11)]:
            if k==15113:
                poly(c,x-2,y-2,x+2,y-2,x+2,y+2,x-2,y+2)
                oval(c,x,y-2,2,1)
            else:
                poly(c,x-3,y+2,x,y-3,x+3,y+2)
                dots(orange,x,y,x+1,y+1)
    else:
        poly(c,1,6,8,2,14,5,14,11,8,14,1,11)
        if k=='sponge':
            line(cream,2,9,8,11,13,9,w=2)
        if k in (1075,1179):
            for y in (10,8):
                line(tan,2,y,8,y+2,13,y)
        poly(c,1,6,8,2,14,5,8,9)
        if k==15094:
            dots(wood,5,6,8,4,8,7,11,5)
    finish()
    if k==1148:
        ImageDraw.Draw(image).rectangle((7,6,9,7),fill=(0,0,0,0))

for k,c in [(1038,cream),(1039,'fff7dc'),(1044,white),(1047,'ffd166'),(1048,'ffc757'),
            (1187,'f2b339'),(1049,'ffe095'),(1188,'b96124'),(1050,'eebb4b'),(1051,'ffc05a'),
            (1053,'f5cf81'),(1063,gold),(1064,'ffad2d'),(1149,'ffd85b'),(1127,'99785c'),(1128,'ab876e'),
            (1160,'f8f6ef'),(2061,'cddedb'),(2062,'ebedf4'),(6334,'e2c49a')]:
    start(k)
    if k in (1050,1063,1127,6334):
        for x in (1,3,5,7):
            line(c,x,11+x//2,x+7,1+x//2,w=2)
            line(cream,x,11+x//2,x+7,1+x//2)
        line(red if k==1063 else wood,5,6,10,10,w=2)
    else:
        boiled = k in (1039,1044,1048,1051,1053,1064,1128,1188)
        if boiled:
            dish(c,red if k in (1048,1051,1188) else pine if k==1128 else silver)
            steam()
        for x in (3,6,9,12):
            y = 5 if boiled else 3+x%2
            low = 9 if boiled else 12
            line(c,x-1,low,x-1,y+2,x,y,x+2,y+1,x+1,low,w=2)
            line(silver if k in (2061,2062) else tan,x,y+1,x,low-1)
            line(white if k in (2061,2062) else cream,x+1,y+1,x+1,y+3)
            if k in (1047,1049,1187,1188,1149):
                line(wood if k==1188 else tan,x-1,7,x+1,8,x,9)
        if k in (1044,1053,1064):
            line(cream,3,8,6,9,12,8)
    finish()

# Fresh egg components and boiled halves
for k,c in [('white','e2eaf4'),(12014,'efe5cc'),('yolk',gold),(12005,white),(12011,'ffad22'),(12015,'fffaf3')]:
    start(k)
    if k in ('white',12014,'yolk'):
        oval('ede0ba' if k=='yolk' else c,8,10,6,3)
        oval(c,8,8,4,4 if k=='yolk' else 2)
    else:
        oval(c,8,8,5,6 if k!=12011 else 5)
        if k==12005:
            oval(gold,8,9,3)
        elif k==12015:
            oval(silver,8,9,3)
    line(white,5,7,6,6)
    finish()

# Braised pulses, spreads and stock
for k,c in [(4002,'933746'),(4008,'c36756'),(4013,'84ae45'),(4018,'ce977c'),(4024,'efc987'),
            (4066,'ebab51'),(4069,'7a283a'),(4093,'ffecbb'),(4094,'be7335'),(4046,'b97530'),
            (4006,'773042'),(4101,'5b2b3e'),('stock409','e9ac49'),(17044,'d69149'),(17045,'cb7528'),
            (17046,'963e25'),(5042,'d59f5d'),(17069,'f6bc52'),(17076,'f8e2a8'),(17058,'efb41d'),(17081,'94c234')]:
    start(k)
    dish(c,ink if k=='stock409' else wood)
    if k=='stock409':
        steam()
        line(cream,4,8,7,7)
        dots(gold,8,8,10,8)
    elif k<=4094 and k!=4006:
        for x,y in [(4,7),(7,6),(11,6),(9,8),(6,9),(12,9)]:
            oval(c,x,y,1 if k==4094 else 2,1)
        if k==4046:
            line(cream,4,7,10,3,9,8)
        else:
            steam()
    else:
        poly(c,3,8,5,5,7,5,9,2,10,5,12,6,13,9,6,10)
        line(tan if k in (4006,4101,17046) else cream,5,7,9,6)
        if k in (4006,17044,17045,17046):
            dots(wood,6,8,9,7,10,9,8,5)
    finish()

# Canned goods, open with visible contents
for k,c in [(4003,'9d3c4b'),(6151,'ecd29a'),(6179,'f5b632'),(6180,gold),(7035,orange),
            (10260,'d98b72'),(10261,'edc2a6'),(10263,'cb7952'),(10283,'cd977b'),(10337,'f07556'),
            (10397,'92765c'),(13013,'fff4c3')]:
    start(k)
    poly(silver,3,4,13,4,13,13,10,14,5,14,3,13)
    line(c,4,9,12,9,w=3)
    line(white,5,8,5,12)
    oval(white,8,5,5,2)
    oval(c,8,5,4,1)
    if k not in (13013,6179):
        for x in (5,8,11):
            oval(c,x,4+x%2,1)
    finish()

# Jam pots, nut butter and thick sauces
for k,c,lid in [('jam','de6324',red),(7154,'ed9426',green),(7013,'c52146',red),(7125,'633363',plum),
        (5037,'c8843e',pine),(17004,'b42719',gold),(17106,'662719',red),(17034,'ec3522',green),
        (17060,'d19d16',wood),(6070,'709a36',pine),(3024,'ffe498',gold),(14016,'f7efe4',silver),
        ('aspic','f6c273',cream)]:
    start(k)
    poly(silver,3,4,13,4,13,12,11,14,5,14,3,12)
    poly(c,4,6,12,6,12,12,11,13,5,13,4,12)
    poly(lid,3,2,13,2,13,4,3,4)
    line(white,5,7,5,10)
    if k==6070:
        for x in (7,10):
            line(pine,x,7,x-1,11,w=2)
    elif k in (17060,17004):
        dots(wood,7,7,11,8,6,10,9,11)
    else:
        oval(cream,9,9,2)
        line(c,8,9,9,9)
    finish()

# Squeeze bottles, condiment cruets and drinks
for k,c,cap in [('ketchup','dc2216',white),(17036,'ec321c',red),(17042,'fff5c7',red),(17043,'f9de8f',red),
        (17059,gold,red),(17005,'ed4a1d',pine),(14002,'c76a1c',red),(14003,'ffc659',wood),
        (14005,'f5db69',green),(4052,'fff0c6',pine),(7156,'fbe658',green),(7149,'efb43b',red),
        (7042,'ff981c',orange),('soy','47211f',red),(17001,'652918',orange),(17006,'c94414',red),
        (17015,'edcf84',tan),(17016,'f9e2a1',green),(17017,'97224a',plum),(17018,'f7b651',green),
        (17090,'492622',gold),(17091,'3f1d2a',plum),(17029,'8a4119',silver),(17031,'4a1d17',green),
        (17108,'ce6e1e',gold),('skim','f3f5f7',silver),('cream','fff6d9',pink),(13014,cream,plum),
        (16002,'cfe4f0',ink),(16010,'ede58a',pine),(16011,'781d3e',gold),(16013,'a94a1c',red),
        (16014,'d8f2f8',silver),(16017,'c76b25',wood),(16020,'ba5623',gold),(16024,'fff8f1',red),
        (16025,'e8a33e',orange),(16050,'f6eacc',pink)]:
    start(k)
    if k in ('ketchup',17036,17042,17043,17059):
        poly(c,4,6,7,4,9,4,12,6,13,13,11,14,5,14,3,13)
        poly(cap,6,4,8,1,10,4)
        oval(cream if k not in (17042,17043) else red,8,9,3,2)
    else:
        neck = 7 if k in (16010,16011,17005,17091) else 5
        r = 3 if neck==7 else 5 if k in ('soy',16013,16017,16020,16050,17006) else 4
        poly(silver,6,2,10,2,10,neck,8+r,neck+2,8+r,13,7+r,14,9-r,14,8-r,13,8-r,neck+2,6,neck)
        poly(c,8-r,neck+2,8+r,neck+2,8+r,13,8-r,13)
        poly(cap,6,1,10,1,10,3,6,3)
        line(cream,6,10,10,10,w=2)
        dots(cap,8,10,8,11)
        if k in ('soy',17006):
            line(cap,4,2,12,2,w=2)
        elif k in (16010,16011):
            line(pine,7,4,9,4,w=4)
    line(white,5,8,5,11)
    finish()

start(16006)
oval(silver,12,8,2,3)
oval(cream,12,8,1)
poly(gold,2,4,11,4,11,13,3,13)
for x in (4,7,10):
    line(cream,x,6,x,11)
    oval(white,x,4,2)
finish()

# Spice shakers
for k,c in [(17072,'c64d22'),(17073,'eb3719'),(17077,'517d39'),(17078,'67a434'),(17079,'ea6028'),
        (17065,'816454'),(17068,'ebae4e'),(17075,'fee2a6'),(17080,'aac83c'),(17056,'d1ab74'),
        (17057,'dd970e'),(16046,'50281d'),(16048,'8c462c')]:
    start(k)
    poly(silver,5,4,11,4,12,13,4,13)
    poly(c,5,6,11,6,11,12,5,12)
    oval(wood if k in (16046,16048) else silver,8,3,4,2)
    dots(ink,6,3,8,2,10,3)
    dots(cream,6,7,7,9,10,8,9,11)
    finish()

# Diced curds, butter, roux and thin sheets
for k,c in [('tofu','fff9e4'),(4032,'f0e4cc'),(4033,'fffbee'),(4038,cream),(4039,'d38b34'),
        (4040,'edaa43'),(4087,'ead9ad'),(4059,'fff0c2'),(4060,'f4c779'),(4091,'f2d899'),
        (9004,'252c36'),(9017,'34452c'),(9028,'bcdce6'),(17053,'f2dab6'),(17051,'74361d'),
        (17082,'bc9163'),('butter','ffe065'),(14017,'ffdc86'),(14018,'fff099'),(13035,'fff5c8')]:
    start(k)
    thin = k in (4040,4059,4060,4091,9004,9017,17053)
    y = 9 if thin else 6
    poly(c,1,y,8,y-4,14,y-1,14,10,7,14,1,11)
    poly(c,1,y,8,y-4,14,y-1,7,y+3)
    if thin:
        line(tan if k not in (9004,9017) else pine,3,9,8,6,12,8)
        if k!=9004:
            line(cream if k!=9017 else green,5,10,8,8,11,9)
    elif k in (4038,17051):
        for x in (4,7,10):
            line(wood if k==4038 else tan,x,8-x//2,x+2,9-x//2)
    elif k in (4032,4039,4087,17082):
        dots(tan if k!=4039 else wood,5,6,7,4,9,6,11,5,8,10,3,9)
    elif k in ('butter',14017,14018):
        poly(cream,1,10,6,12,11,11,7,14,2,13)
        line(tan,5,5,11,8,11,11)
    else:
        line(white,3,6,7,4)
    finish()

for k,c in [('cheese',gold),(13038,'f9d786'),(13039,'f1e9c6'),(13055,'fffce9'),(13056,white),
            (13057,'f3f0dc'),(13058,'fff6db'),(13025,'f5f6ff'),(13017,'fff8e8'),(13042,'ffecbe'),(13047,'fff4db')]:
    start(k)
    if k in ('cheese',13038,13039):
        poly(c,1,9,10,2,14,6,14,12,2,14)
        poly(c,1,9,10,2,14,6,11,8)
        for x,y in [(5,10),(9,6),(11,10)]:
            if k==13039:
                line('498a86',x-1,y-1,x+1,y,x,y+1)
            else:
                oval(orange if k=='cheese' else tan,x,y,1)
    elif k in (13056,13057):
        oval(c,8,9,6,4)
        oval(c,8,6,5,3)
        if k==13056:
            oval(c,5,10,4)
        else:
            dots(tan,5,6,7,4,10,6)
    else:
        if k in (13042,13047):
            poly(tan,4,7,12,7,8,14)
            line(wood,6,8,9,11)
            line(cream,10,8,7,11)
        else:
            dish(c,silver if k==13025 else tan)
        if k in (13017,13047):
            for r in (5,3,2):
                oval(c,8,2+r,r,2)
            line(c,7,1,8,3)
        elif k!=13025:
            oval(c,8,6,5,4)
            if k==13058:
                for x in (5,8,10):
                    oval(c,x,6+x%3,2)
        else:
            line(silver,10,8,14,2,w=2)
    finish()

# Sprouts and drained, dried or lightly cooked produce
for k,c in [(6287,gold),(6291,lime),(6008,'88b130'),(6011,'578e29'),(6172,'ab171e')]:
    start(k)
    for x in (3,7,11):
        line(cream if k in (6287,6291) else c,x-2,13,x+2,7,x+1,3,w=2)
        if k not in (6011,6172):
            oval(c,x+1,4,1,2)
        elif k==6172:
            line(wood,x+1,3,x+3,1)
    finish()

for k,c in [(2006,'ad5236'),(2019,'f4d693'),('steamed','ffe2a9'),(6002,'7e982c'),(6049,'ff9c23'),
            (6053,'7d922b'),(6134,'f4faec'),(6150,'f9cd8b'),(6235,'b7ca63'),(6268,'518437'),
            (6357,'637e21'),(6358,'28662c'),(6372,'366b57'),(9045,'3d6141'),('shiitake','834521'),
            (8007,'583537'),(8040,'aa6842'),(7008,'ed7e1b'),(7022,'b03d38'),(7082,'562743'),
            (7116,'c1d974'),(7117,'563141'),(7148,'fff5b0'),(5035,'d99559'),(5045,'a95527'),
            (5036,'e5a043'),(5040,'a65a32')]:
    start(k)
    if k in (6002,6053,6235,6268,6357,6358,6372,9045):
        for x,y in [(5,7),(10,6),(11,10),(6,11)]:
            oval(c,x,y,3,2)
            line(lime if k!=6372 else silver,x-2,y+1,x+1,y-1)
        if k in (6002,6268,6357,6358):
            steam()
        if k==6372:
            dots(white,5,4,3,7,8,6,12,10)
    elif k in (2006,2019,'steamed',6049,6134,6150,7148):
        for x,y in [(6,7),(10,10)]:
            oval(pine if k==6049 else c,x,y,4,3)
            oval(gold if k==2006 else c,x,y-1,4,2)
            if k in (6150,7148):
                line(tan,x-2,y,x+1,y-2)
        if k!=7148:
            steam()
    elif k in ('shiitake',8007,8040):
        for x,y in [(5,6),(10,10)]:
            oval(c,x,y,4,3)
            line(tan if k!=8007 else ink,x-2,y,x,y-2,x+2,y)
            line(wood,x,y,x+1,y+2)
        if k!='shiitake':
            steam()
    else:
        for x,y in [(5,5),(11,7),(6,11),(11,12)]:
            oval(c,x,y,2,3 if k==5040 else 2)
            if k!=7116:
                line(wood if k not in (7082,7117) else plum,x-1,y+1,x,y-1)
        if k==5036:
            dots(cream,5,4,6,11,11,6)
    finish()

# Minced meats, sausage links and deli slices
for k,c in [('mince','d82b3b'),(11089,'c0233c'),(11163,'f26869'),(11230,'ee997f')]:
    start(k)
    oval(c,8,9,6,4)
    for x in (4,7,10):
        for y in (6,10):
            oval(c,x,y,2,1)
            line(pink if k!=11230 else cream,x-1,y,x,y-1,x+2,y)
    finish()

for k,c in [(11186,'b43b19'),(11187,'c14b36'),(11188,'861f25'),(11192,'9f5140'),(11194,'f78877')]:
    start(k)
    for x in ([3,8] if k in (11186,11194) else [5]):
        r = 2 if x!=5 else 4
        line(c,x-2,13,x+5,2,w=2)
        for j in range(4):
            oval(c,x+j,10-j*2,r)
        if x==5:
            oval(pink if k!=11192 else tan,x,10,3)
            dots(cream,4,9,6,10,5,12,7,8)
        else:
            line(cream,x,8,x+2,5)
    finish()

for k,c in [(11175,'f28984'),(11176,'ff928c'),(11181,'e05852'),(11182,'bd3c3a'),(11183,'ed6662'),(11315,'ae3a17')]:
    start(k)
    if k in (11175,11176):
        oval(red,9,7,5,5)
        oval(c,6,9,5,5)
        oval(cream,6,8,4,4)
        oval(c,6,8,3,3)
        if k==11176:
            line(cream,5,8,8,6)
    else:
        for y in (9,13):
            line(c,2,y,6,y-4,9,y-3,13,y-7,w=4)
            line(tan if k==11315 else cream,2,y,6,y-4,9,y-3,13,y-7)
    finish()

# Grilled meat has sear marks; poached cuts have lighter edges and steam.
for k,c in [('porkRoast','c47639'),(11125,'d49a83'),('porkBoil','e4b193'),(11223,'edc292'),
            ('thighBoil','f0c5a6'),(11249,'b5745a'),(11222,'bb561c'),('thighRoast','d88426'),
            (11253,'8c3922'),(11288,'df8b42'),('fish','efd7bc'),(10136,'ed7a37'),(10206,'d4974e'),
            (10208,'eee0ba'),(10209,'c3a784'),(10434,'f69968'),(10452,'c4937c')]:
    start(k)
    if k in (11223,'thighBoil',11222,'thighRoast'):
        line(cream,4,12,8,8,w=3)
        oval(cream,3,13,1)
        oval(cream,5,14,1)
        oval(c,9,7,5,5)
        oval(c,7,9,3)
    elif k in ('fish',10136,10206,10208,10209,10434,10452):
        poly(ink,1,10,10,3,14,6,13,10,6,14,1,13)
        poly(c,1,9,9,2,13,4,14,7,7,12,1,11)
        line(cream,5,7,7,7,10,10)
    else:
        oval(c,8,9,6,4)
        oval(c,9,7,5,4)
        line(tan,3,8,6,5,10,4)
    if k in ('porkRoast',11222,'thighRoast',11253,11288,10136,10206):
        for x in (5,8,11):
            line('73351a',x,11-x//2,x+2,13-x//2)
    elif k not in ('fish',10208,10209):
        steam()
    else:
        dots(white,8,6,6,8,10,7,11,5)
    finish()

for k,c in [(10006,'bc8c5d'),(10048,'ad9584'),(10049,'a96434'),(10156,'c78746'),(10248,'e9aa6b')]:
    start(k)
    poly(wood,10,5,11,1,14,1,13,4,14,6)
    oval(c,7,8,5,4)
    if k in (10006,10248):
        oval(c,5,7,4,3)
        oval(c,9,10,4,3)
        line(cream,2,13,11,4)
    else:
        oval(cream,4,10,1)
        dots(ink,4,10)
    if k==10048:
        steam()
    else:
        for x in (5,7,9):
            line(wood,x,12-x,x+2,14-x)
    finish()

for k,c in [(10092,'e7996b'),(10202,'f86568'),(10203,'e5956a'),(10379,white),(10445,'f7f3dd')]:
    start(k)
    if k in (10202,10203):
        for x in (5,10):
            oval(c,x,8,3,5)
            dots(cream,x-1,6,x,8,x+1,10)
    elif k==10379:
        for x,y in [(9,6),(6,10)]:
            oval(pink,x,y,5,4)
            oval(white,x,y+1,4,3)
            line(white,x-4,y+3,x+4,y+3,w=2)
    else:
        dish(c)
        for x in (4,7,10):
            line(c,x-1,7,x,4,x+2,6,x+1,9,w=2)
            dots(ink if k==10445 else tan,x,4)
    finish()

for k,c in [(10322,'f35227'),(10336,'e33217'),(10362,'ad2341'),(10416,'f7ac2d'),(10417,'cf7849'),(10418,'fff2dd')]:
    start(k)
    if k in (10416,10322):
        poly(red,2,10,5,11,5,14,1,14)
        for x in range(5,13,2):
            oval(c,x,16-x,2,3)
            dots(cream,x-1,15-x)
        if k==10322:
            line(cream,8,6,10,8)
    elif k==10336:
        for x in (2,5,10,13):
            line(c,8,7,x,11,x-1,14,w=2)
            dots(cream,x,11)
        oval(c,8,8,5,3)
        steam()
    elif k==10362:
        for x in (3,7,11):
            line(c,x,4,x+2,9,x,13,w=3)
            dots(cream,x,6,x+1,9,x,12)
    else:
        poly(c,8,1,13,6,11,6,11,11,5,11,5,6,3,6)
        for x in (5,7,9,11):
            line(c,x,10,x-2,14)
        line(cream,6,7,10,7)
    finish()

start(12002)
oval('dfc18e',8,8,4,5)
line('f2dcb1',5,7,6,5,8,4)
for x,y in ((9,5),(5,9),(8,10),(11,8)):
    dots('613126',x,y,x-1,y,x,y+1)
dots('986034',7,7,10,11,8,12,9,7,6,6)
finish()

# Frilled mizuna stalks, rounded cress and the three leaflets of mitsuba.
for k in (6072,6077,6276):
    start(k)
    for i,(x,y) in enumerate(((3,6),(8,3),(12,6))):
        line('bbdc7a',7+i,14,x,y,w=2)
        if k==6077:
            for j in range(3):
                oval(('479547','68ae49','8cc454')[j], x+(1 if i==0 else -1 if i==2 else 0)*j,y+4-2*j,2)
        elif k==6072:
            for j in range(3):
                a,b=x+(1-i)*j,y+2*j
                poly(('80c03a','529832','478932')[j],a-2,b-1,a,b,a+2,b-2,a+1,b+1,a,b+2,a-1,b+1)
            line('f4f5c7',7+i,14,x+(1-i)*2,y+5)
        else:
            poly('409a48',x-2,y,x-1,y,x,y-2,x+2,y,x+2,y+2,x,y+4,x-2,y+2)
            line('98c960',x,y,x,y+3)
    finish()
start(6159)
poly('dfdb78',5,13,4,8,9,2,13,1,13,7,9,13)
poly('f9e88c',3,12,3,7,10,2,8,7,7,13)
poly('f6f2be',3,10,6,10,12,4,11,10,6,14,3,13)
line('ffffdc',4,12,8,9,10,6)
dots('ced77b',11,3,9,4,7,5)
finish()

# Field produce: visibly different hulls, leaf margins and berry clusters.
for key, husk, light in [(1013,'dab775','ffefa9'),('barley_grain','c88542','f7d77c'),
                         ('oat_grain','d6bb81','f9ecc0'),('rye_grain','998460','e7c476'),
                         (1131,'ed9120','ffdc42'),(1167,'eac79a','fff7c1'),(1001,'c75750','ffc687'),
                         ('cumin_seed','9e6442','deb977')]:
    start(key)
    if key==1131:
        poly('6c9833',2,13,2,5,5,9,14,7,10,13)
        for x,y in [(10,3),(12,5),(7,5),(9,7),(4,7),(6,9),(8,11)]:
            oval(husk,x,y,2)
            dots(light,x-1,y-1,x,y-1)
        poly('8bbb3c',1,10,4,12,10,12,5,14,2,14)
    elif key in (1167,1001,'cumin_seed'):
        for x,y in [(4,6),(9,4),(12,7),(8,8),(3,10),(6,12),(11,11)]:
            if key=='cumin_seed':
                line(husk,x-2,y+1,x+1,y-1,w=2)
            else:
                oval(husk,x,y,2)
            dots(light,x-1,y,x,y-1)
    else:
        for n,(x,y) in enumerate(((6,7),(10,5),(11,9))):
            line(husk,x,y,x-5,y+6)
            for i in range(3):
                oval(husk,x-i,y+i,1,2)
                oval(husk,x-i+2,y+i+1,2,1)
                dots(light,x-i,y+i-1,x-i+2,y+i)
            if key!='oat_grain':
                line(light,x+1,y-2,x+3,y-4)
    finish()

for key, color, stalk in [(6005,'72be52','a7d874'),(6012,'96b959','ede1b4'),(6030,'9ac437','62993b'),
        (6099,'6da743','c1da82'),(6117,'64be59','a3ce61'),(6165,'388653','92436b'),
        (6209,'edf0d9','589b43'),(6301,'70945e','a7be90'),(6310,'66884c','df4053'),
        ('sage_leaf','91b993','5c8857'),('thyme_sprig','7c9c41','799345')]:
    start(key)
    for n,(x,y) in enumerate(((4,4),(9,3),(12,7))):
        line(stalk,4+n,13,x,y,w=2 if key in (6012,6310,6165) else 1)
        if key in (6030,6209,'thyme_sprig',6117):
            for i in range(3):
                oval(color,x-i,y+i*2,1)
                dots(lime,x-i+1,y+i*2)
        elif key in (6099,6301,6005):
            poly(color,x-2,y,x-1,y+2,x-2,y+3,x,y+5,x+2,y+1,x+1,y+1,x+1,y-2)
            line(stalk,x,y,x-1,y+4)
        else:
            oval(color,x,y,2,2 if key in (6012,6310) else 3)
            line(stalk,x+1,y-1,x-1,y+2)
    finish()

for key,c in [(6081,'bdd77e'),(6263,'348349'),(6315,'b35b48')]:
    start(key)
    poly('9fc266',4,13,5,10,2,5,7,8,12,5,8,13)
    if key==6081:
        oval(c,7,9,5,4)
        for x in (4,8,12):
            line('66943c',7,8,x,3)
            oval(green,x,3,2,1)
        dots(cream,4,8,5,7,6,7)
    else:
        for x,y in [(4,6),(8,4),(12,6),(7,7)]:
            oval(c,x,y,2,2 if key==6263 else 3)
            dots('87bc46' if key==6263 else 'ef8866',x-1,y-1,x,y-2,x+1,y)
        if key==6315:
            poly('88b648',2,8,6,10,7,7,10,10,13,9,9,13,4,13)
    finish()
for key,c in [(6183,'eb3627'),(7060,'b7cf4c'),('peppercorn','514943'),('sansho_berry','7ca634')]:
    start(key)
    stem(7,4)
    clusters = ((6,6),(11,8),(5,11)) if isinstance(key,int) else ((6,5),(10,5),(12,9),(8,9),(4,9),(6,12))
    for x,y in clusters:
        oval(c,x,y,3 if isinstance(key,int) else 2)
        dots('ffd79a' if key==6183 else 'c4cc9f',x-1,y-1)
        if key==6183:
            line(pine,x-2,y-2,x,y-1,x+1,y-3)
        if key==7060:
            line('e0ec81',x+1,y-2,x+2,y,x+1,y+2)
    finish()

start(7171)
poly('4e883b',1,6,14,6,12,11,9,13,5,13,2,10)
poly('d2e697',1,6,14,6,11,10,7,12,4,10)
poly('ffc833',2,5,13,5,11,9,8,10,5,9)
dots('845232',5,7,8,8,11,6)
finish()
start('turmeric_root')
for x,y in ((4,7),(10,9),(7,11),(8,5)):
    oval('bd7938',x,y,2,3)
    line('eaba52',x-1,y+1,x+1,y)
oval(orange,10,4,3,2)
line('ffd248',8,4,11,3)
finish()
for k,c in [('cumin_powder','b78446'),('turmeric_powder','fbab0d')]:
    start(k)
    dish(c)
    poly(c,3,9,6,6,8,4,13,9,9,11,5,10)
    dots('ffda76',6,7,8,6,10,8,5,9)
    finish()

assert ids == art.keys(), ids-art.keys()
ids.add('portion')
start('portion')
poly('e8bc7f',4,2,7,3,11,1,10,5,13,9,12,13,9,14,3,13,2,9,6,5)
poly('ffe4ac',4,9,7,6,9,7,10,12,5,12)
line(tan,7,7,6,10)
line('903d28',5,5,11,5,w=2)
line('bf5636',8,5,12,3,14,5,10,5,13,8)
finish()

assert len({im.tobytes() for im in art.values()}) == len(ids)
textures = assets / 'textures/item'
models = assets / 'models/item'
for folder in (textures,models):
    folder.mkdir(parents=True,exist_ok=True)
sheet = Image.new('RGB',(18*20,20*((len(ids)+17)//18)), '#adadae')
vanilla, _ = tables()
for n,(key,im) in enumerate(art.items()):
    name = key if key=='portion' or key in saltern else 'food_'+key.lower()
    if key in vanilla:
        model = {'parent': vanilla[key].replace(':', ':item/')}
    else:
        im.save(textures / (name+'.png'))
        model = {'parent':'minecraft:item/generated','textures':{'layer0':'cooking_engine:item/'+name}}
    (models / (name+'.json')).write_text(json.dumps(model)+'\n')
    sheet.paste(im,(n%18*20+2,n//18*20+2),im)
sheet.resize((sheet.width*4,sheet.height*4),Image.Resampling.NEAREST).save('/tmp/ingredients137.png')
print(len(ids)-1-len(saltern),'ingredients + portion + saltern')
