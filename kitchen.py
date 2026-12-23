"""Free-form single vessel experiments. Run python kitchen.py trials27.txt."""
import argparse
from collections import Counter
import csv
import json
import math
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


COMPONENTS = ('water','fat','protein','starch','sugar','salt','other')


class Trial(list):
    layers = 0
    cells = False
    shrink = False
    fiber = None
    water36 = False
    flow37 = False
    covered37 = False
    meal40 = False
    source = None
    zones = None
    spatial = False
    auto406 = False
    features = '111'
    broth = False
    grid = None
    pan = None


def parse(text):
    trials = [Trial()]
    for n, line in enumerate(text.splitlines(), 1):
        parts = line.split('#')[0].split()
        if not parts:
            continue
        trial = trials[-1]
        if trial.broth and parts!=['---']:
            raise ValueError('serve broth は最後に指定してください')
        match parts:
            case ['serve','broth'] if trial.meal40 and trial:
                if not any(op=='add' and key!='kelp' and not thickness(key) for op,key,_,_ in trial):
                    raise ValueError('液相がありません')
                trial.broth=True
            case ['---'] if trial:
                trials.append(Trial())
            case ['grid', shape, diameter, layers, *opt] if not trial and not trial.pan and not trial.grid:
                dimension = {'slab': 1, 'cylinder': 2, 'sphere': 3}.get(shape)
                if not dimension or len(opt)>1 or not 2 <= int(layers) <= 64:
                    raise ValueError('形状、層数、刻み幅を確認してください')
                mm = 0 if diameter=='auto' and dimension==3 else number(diameter, 1, 200)
                trial.grid = (dimension, mm, int(layers), number(opt[0], .05, 30) if opt else 1.)
            case ['env', sec, temp, h] if trial and trial.grid:
                trial.append(('env', number(sec,.01,20000), number(temp,0,100), number(h,.01,1e9)))
            case ['pan', metal, temp, kg, cm, *extra] if not trial and not trial.grid and trial.pan is None and metal in ('iron', 'aluminum'):
                if extra[1:] in (['cells','meal'],['cells','meal','lid']):
                    trial.meal40=True
                    extra[2]='flow'
                if extra[1:]==['cells','flow','lid']:
                    trial.covered37=True
                    extra.pop()
                if extra[1:]==['cells','flow']:
                    trial.flow37=True
                    extra[2]='water'
                if extra[1:]==['cells','water']:
                    trial.water36=True
                    extra.pop()
                if len(extra)==3 and extra[1]=='cells' and extra[2] in ('plane','normal'):
                    trial.fiber=extra[2]
                    extra[2]='shrink'
                if len(extra)==3 and extra[1:]==['cells','shrink']:
                    trial.shrink=True
                    extra.pop()
                if len(extra)==2 and extra[-1]=='cells':
                    trial.cells=True
                    extra.pop()
                if extra:
                    if len(extra)!=1 or not 2<=int(extra[0])<=64:
                        raise ValueError('鍋の層数は2〜64の整数です')
                    trial.layers = int(extra[0])
                trial.pan = (metal, number(temp, 0, 500), number(kg, .2, 10), number(cm, 10, 60))
            case ['zones', mm, centre, mid, *mode] if trial.meal40 and not trial and trial.zones is None:
                if mode and mode not in (['spatial'],['auto']):
                    raise ValueError('zones の追加指定は spatial または auto です')
                trial.spatial=bool(mode)
                trial.auto406=mode==['auto']
                trial.zones=(number(mm,.2,20),number(centre,0,1),number(mid,0,1))
                if sum(trial.zones[1:])>1 or trial.features[0]=='0':
                    raise ValueError('鍋の入熱比または蒸気設定が不正です')
            case ['source', kind, lift, *opts] if trial.meal40 and not trial and trial.source is None and trial.zones is None:
                factors={'net':1.,'gas':.352,'ih':.776,'wood':.13}
                if kind not in factors or (kind=='ih' and trial.pan[0]!='iron'):
                    raise ValueError('熱源または鍋の材質を確認してください')
                if opts and (len(opts)!=1 or len(opts[0])!=3 or set(opts[0])-set('01')):
                    raise ValueError('蒸気、保水、反転は各0か1')
                trial.source=(factors[kind],number(lift,0,1))
                if opts:
                    trial.features=opts[0]
            case ['cut', key, *opts] if trial.cells and len(opts)<=1:
                face = opts[0] if opts else 'up'
                if face not in ('up','down') or key not in FOODS or not thickness(key):
                    raise ValueError('cut の対象は固形食材、向きは up / down です')
                trial.append(('cut',key,face,0))
            case ['knead',work,rest] if trial.meal40 and trial:
                if any(op!='knead' and not (op=='add' and key in ('flour','water','salt','oil'))
                       for op,key,_,_ in trial):
                    raise ValueError('こねる工程は小麦粉・水・塩・油の混合時のみです')
                weights=Counter()
                for op,key,g,_ in trial:
                    if op=='add':
                        weights[key]+=int(g*1000+.5)
                h=100*weights['water']/max(1,weights['flour'])
                if not weights['flour'] or not 32<=h<=70:
                    raise ValueError('加水率は32〜70%です')
                trial.append(('knead',number(work,0,300),number(rest,0,7200),h))
            case ['whip',sec] if trial.meal40 and trial:
                if any(s[0]!='whip' and not (s[0]=='add' and s[1]=='cream' and s[3]==10) for s in trial):
                    raise ValueError('whip は10℃の生クリーム単独に対応します')
                trial.append(('whip',number(sec,1,3599),0,0))
            case ['dynamics',mode,lift,bite] if trial.auto406 and trial and trial[-1][0]=='add' and mode in ('steam','pan'):
                trial.append(('dynamics409',number(lift,0,100),number(bite,.01,200),mode))
            case [kind, mm, temp, *items] if kind in ('wrap','coat','pour') and trial.auto406:
                if not any(x[0]=='layer' for x in trial) or not items:
                    raise ValueError('先に中身を layer で指定してください')
                seal=number(items.pop(0),0,1) if kind=='wrap' else 0
                pieces=int(items.pop(0)) if kind=='wrap' and items else 1
                if not 1<=pieces<=256:
                    raise ValueError('個数は1〜256')
                if not 2<=len(items)<=24 or len(items)%2 or any(k not in FOODS for k in items[::2]):
                    raise ValueError('被覆の材料が不正です')
                mix=[(k,int(number(g,.02,100000)*1000+.5)) for k,g in zip(items[::2],items[1::2])]
                for side in (['layer'] if kind=='pour' else ['under','layer']):
                    face=tuple((k,(n if kind=='pour' else n//2 if side=='under' else n-n//2)/1000) for k,n in mix)
                    if sum(g for k,g in face)*1000<10*trial.layers:
                        raise ValueError('被覆量が不足しています')
                    trial.append((side,number(mm,1,60),number(temp,0,100),face))
                trial.append((kind+'408',seal,pieces,0))
            case [side, mm, temp, *items] if side in ('layer','under') and trial.auto406:
                if not 2<=len(items)<=24 or len(items)%2 or any(k not in FOODS for k in items[::2]):
                    raise ValueError('layer/under 厚さmm 初温℃ 食材 g ...')
                mix=tuple((k,number(g,.01,100000)) for k,g in zip(items[::2],items[1::2]))
                if sum(g for k,g in mix)*1000<10*trial.layers:
                    raise ValueError('層の質量が不足しています')
                trial.append((side,number(mm,1,60),number(temp,0,100),mix))
            case ['restack'] if trial.auto406 and any(x[0] in ('layer','under') for x in trial):
                trial.append(('restack',0,0,0))
            case ['flip'] if trial.auto406 and any(x[0] in ('layer','under') for x in trial):
                trial.append(('flip',0,0,0))
            case ['peel',force] if trial.auto406 and any(x[0] in ('layer','under') for x in trial):
                trial.append(('peel',number(force,0,1),0,0))
            case ['place', loc] if trial.spatial and not trial.auto406 and trial and trial[-1][0]=='add':
                if loc not in ('centre','mid','rim') or not thickness(trial[-1][1]):
                    raise ValueError('固体投入の直後に centre / mid / rim を指定してください')
                trial.append(('place',('centre','mid','rim').index(loc),0,0))
            case ['toss', hz, fraction, rise] if trial.meal40 and trial and not trial.covered37:
                trial.append(('toss',number(hz,0,5),number(fraction,0,1),number(rise,0,300)))
            case ['press', load] if trial.water36 and trial:
                trial.append(('press',number(load,0,100),0,0))
            case ['fire', sec, watts, stir] if trial and trial.pan:
                trial.append(('fire', number(sec, .01, 3600), number(watts, 0, 10000),
                              number(stir, 0, 1)))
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
            case ['heat' | 'hold' as op, sec, temp, stir] if trial and not trial.pan and not trial.grid:
                lo, hi = (0, 500) if op == 'heat' else (-45, 100)
                trial.append((op, number(sec, .01, 20000), number(temp, lo, hi),
                              number(stir, 0, 1)))
            case _:
                raise ValueError(f'{n}行目の食材または操作を確認してください')
    if not trials[-1] or sum(map(len, trials)) > 256:
        raise ValueError('空の試行または合計256操作超過')
    return trials


SIZES = {'rice': 3, 'grain': 3, 'chicken': 14, 'beef': 14, 'pork': 14,
         'mince': 4, 'ham': 5, 'fish': 12, 'tofu': 16, 'potato': 15,
         'onion': 6, 'leek': 4, 'chive': 3, 'shiitake': 7, 'loaf': 15}
PART_FIELDS = ('mass_mg mm shell_C core_C water_mg fat_mg salt_mg coat clumps brown '
               'shell_den core_den hot_s pepper clove cinnamon basil patch_C toast charred fry_s').split()


def thickness(key):
    role = ROLES.get(key, key)
    if role in SIZES:
        return SIZES[role]
    food = FOODS[key]
    name = food.get('name', '')
    if any(x in name for x in ('粉', '汁', 'ペースト', 'ピューレ', '液', 'ソース', '油')):
        return 0
    return {'02': 15, '06': 6, '07': 8, '08': 7, '10': 12, '11': 14}.get(
        food['origin'][:2], 0) if key.startswith('jp') else 0


def compile_trials(trials, pieces=False, trace411=False, calibrated411=False, tissue413=False,carry414=None):
    if carry414 is not None and (len(carry414)!=len(trials) or not trace411):
        raise ValueError('one broth per traced run')
    for i, trial in enumerate(trials):
        broth=None if carry414 is None else carry414[i]
        if broth is not None and sum(k=='aspic' for op,_,_,items in trial if op in ('layer','under') for k,g in items)!=1:
            raise ValueError('expected one aspic slot')
        yield f'@run{i}'
        if tissue413:yield 'tissue413'
        structured = pieces or trial.pan is not None or trial.grid is not None
        if structured:
            yield 'vessel28'
        if trial.pan:
            yield 'setup29 '+' '.join(map(str, trial.pan))
        if trial.meal40:
            yield 'meal40'
            factor,lift=trial.source or (1.,0.)
            yield f'model403 {factor} {lift} ' + ' '.join(trial.features)
            if trial.zones:
                yield 'rings404 '+' '.join(map(str,trial.zones))
        if trial.covered37:
            yield 'cover37'
        if trial.spatial:
            yield 'spatial405'
        if trial.auto406:
            yield 'auto406'
            if trace411:yield 'trace411'
            if calibrated411:yield 'calibrate411'
        count = 0
        spare=32-sum(x[0] in ('layer','under') for x in trial)-sum(op=='add' and bool(thickness(key) or key=='kelp') for op,key,_,_ in trial)
        available = {}
        for j, (op, a, b, c) in enumerate(trial):
            if op == 'add':
                mm = (2 if trial.flow37 and a=="kelp" else thickness(a)) if structured else 0
                if trial.grid:
                    if c>100:
                        raise ValueError('多層計算の初期温度は100℃以下です')
                    dim,diameter,layers,step = trial.grid
                    mm = diameter or 1
                target = f'p{j}' if mm else 'main'
                # One material batch, radial cohorts, one public action.
                n=1
                if trial.auto406 and 0<mm<=6 and a!='kelp' and spare>=2:
                    area=math.pi*(trial.pan[3]/200)**2
                    if b*.001/mm >= .35*area and b*1000>=30*trial.layers:
                        n=3
                        spare-=2
                count += n if mm else 0
                if mm and trial.cells:
                    targets=[target] if n==1 else [f'{target}_{k}' for k in range(n)]
                    available.setdefault(a, []).extend(targets)
                if count > 32:
                    raise ValueError('固形食材は1試行32回までです')
                if n>1:
                    yield f'scatter406 {target} {a} {b} {mm} {c} {n}'
                else:
                    yield f'add {target} {a} {b} {mm} {c}'
                if trial.layers and mm:
                    if trial.cells and b*1000<10*trial.layers:
                        raise ValueError('多層の固形食材は1層あたり10 mg以上を指定してください')
                    mode = 'cells32' if trial.cells else 'couple31'
                    if trial.shrink and ROLES.get(a,a) in ('chicken','pork','beef','jp11127'):
                        mode=trial.fiber+'35' if trial.fiber else 'shape34'
                    if trial.water36:
                        mode='muscle36' if ROLES.get(a,a) in ('chicken','pork','beef','jp11127') else 'water36'
                        if trial.flow37:
                            mode='meat37' if mode=='muscle36' else 'flow37'
                    for token in targets if trial.cells else [target]:
                        yield f'{mode} {token} {trial.layers}'+(f' {a}' if trial.flow37 or tissue413 else '')
                if trial.grid:
                    yield f'grid30 {target} {dim} {layers} {diameter}'+(f' {a}' if tissue413 else '')
            elif op in ('layer','under'):
                count+=1
                if count>32:
                    raise ValueError('固体は32群までです')
                target=f'p{j}'
                for key,g in c:
                    if key=='aspic' and broth is not None:
                        yield from broth.commands(target,a,g)
                    else:
                        yield f'add {target} {key} {g} {a} {b}'
                main=max(c,key=lambda x:x[1])[0]
                mode='meat37' if main in ('pork','beef','chicken') else 'flow37'
                yield f'{mode} {target} {trial.layers} {main}'
                yield f'layer407 {target} {op}'
            elif op=='dynamics409':
                yield f'dynamics409 {c} {a} {b}'
            elif op in ('wrap408','coat408','pour408'):
                yield f'{op} {a} {b}'
            elif op=='restack':
                yield 'restack407'
            elif op=='flip':
                yield 'flip407'
            elif op=='peel':
                yield f'peel407 {a}'
            elif op == 'knead':
                yield f'knead main {c} {a} {b}'
            elif op == 'whip':
                yield f'whip main {a}'
            elif op == 'place':
                yield f'place405 p{j-1} {a}'
            elif op == 'toss':
                yield f'toss402 {a} {b} {c}'
            elif op == 'press':
                yield f'press36 {a}'
            elif op == 'cut':
                targets=available.pop(a, [])
                if not targets:
                    raise ValueError(f'{a} に未切断の食材がありません')
                for target in targets:
                    yield f'split33 {target} {b}'
            elif op == 'env':
                yield f'env30 {a} {b} {c} {trial.grid[3]}'
            elif op == 'fire':
                yield f'power29 {a} {b} {c}'
            elif structured and count:
                yield f'pan28 {a} {b} {c}'
            elif op == 'heat':
                yield f'heat main - {a} {b} {c}'
            else:
                yield f'hold main {a} {b} {c}'
            duration = (120 if trial.meal40 else 45) if j == len(trial)-1 else 1
            target = '*' if structured else 'main'
            if trial.broth and j==len(trial)-1:
                yield 'chew * 6.2 1.2 1 1.5 1'
                target='main'
            yield f'chew {target} 6.2 1.2 {duration} 1.5 1'


def split_output(raw):
    data, snapshots = [], []
    for line in raw.splitlines():
        if line.startswith('#step,'):
            snapshots.append(dict(vapor_mg=int(line.split(',')[1]), parts=[]))
        elif line.startswith('#structure415,'):
            _,node,soft,burn=line.split(',')
            snapshots[-1].setdefault('structure415',{})[node]=(float(soft),float(burn))
        elif line.startswith('#rx412,'):
            _,node,*values=line.split(',')
            snapshots[-1].setdefault('rx412',{})[node]=list(map(float,values))
        elif line.startswith('#stock411,'):
            _,node,origin,*values=line.split(',')
            snapshots[-1].setdefault('stocks411',{}).setdefault(node,{})[origin]=list(map(int,values[:7]))+list(map(float,values[7:]))
        elif line.startswith('#thermal,'):
            values = list(map(float, line.split(',')[1:]))
            keys = 'dimension layers diameter_mm density cp conductivity alpha_mm2_s energy_J drift_J t90_s'.split()
            snapshots[-1]['parts'][-1]['thermal'] = dict(zip(keys, values[:10], strict=True),
                                                          temperatures=values[10:], trace=[])
        elif line.startswith('#profile,'):
            snapshots[-1]['parts'][-1]['thermal']['trace'].append(list(map(float,line.split(',')[1:])))
        elif line.startswith('#family406,'):
            snapshots[-1]['parts'][-1]['family'],snapshots[-1]['parts'][-1]['condensed_mg']=map(int,line.split(',')[1:])
        elif line.startswith('#phase409,'):
            _,token,*terms=line.split(',')
            snapshots[-1].setdefault('pockets',{})[token]=dict(zip(
                'melt gas_mg volume_ml latent_J initial_mg retained_mg leaked_mg limit_kPa lift_N bite_N pieces'.split(),
                map(float,terms),strict=True))
        elif line.startswith('#order408,'):
            snapshots[-1]['stack_order']=line.split(',')[1:]
        elif line.startswith('#surface408,'):
            _,kind,outer,inner,cover,pressure,peak,broken,leak,wick,seal=line.split(',')
            snapshots[-1].setdefault('surfaces',[]).append(dict(kind=kind,outer=outer,inner=inner,
                cover=float(cover),kPa=float(pressure),peak_kPa=float(peak),broken=broken=='true',
                leak_mg=int(leak),wick_mg=int(wick),seal=float(seal)))
        elif line.startswith('#link407,'):
            _,lo,hi,active,bond,j,w,s,u=line.split(',')
            snapshots[-1].setdefault('links',[]).append(dict(lower=lo,upper=hi,active=active=='true',
                bond=float(bond),heat_J=float(j),water_mg=int(w),salt_mg=int(s),sugar_mg=int(u)))
        elif line.startswith('#cycle406,'):
            snapshots[-1]['cycle']=dict(zip('families joined emitted_mg condensed_mg returned_J gas_J bridge_mg bridge_salt_mg bridge_sugar_mg'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#local405,'):
            snapshots[-1]['parts'][-1]['local']=dict(zip(
                'centre mid rim contact_C area_m2s evaporated_mg'.split(),map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#rings404,'):
            snapshots[-1]['zones']=dict(zip('centre_C mid_C rim_C peak_C trapped_mg escaped_mg'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#source403,'):
            snapshots[-1]['source403']=dict(zip(
                'gross_J rejected_J plume_mg peak_mg turn_events'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#contact402,'):
            snapshots[-1]['contact402']=dict(zip(
                'seconds baseline_m2s contact_m2s exposed_m2s lifted_m2s'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#pan,'):
            keys = 'temp_C capacity_J_K input_J loss_J food_J hot_s fresh_J stored_J vapor_J residual_J'.split()
            snapshots[-1]['pan'] = dict(zip(keys, map(float, line.split(',')[1:]), strict=True),
                                         trace=[])
        elif line.startswith('#input,'):
            snapshots[-1]['input_mg'] = dict(zip(COMPONENTS, map(int,line.split(',')[1:]), strict=True))
        elif line.startswith('#matrix40,'):
            snapshots[-1]['parts'][-1]['matrix']=dict(zip(
                'air inversion viscosity drops_mg cream_mg network crisp crystals_mg simmer_s'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#serve40,'):
            snapshots[-1]['serving_heat']=dict(zip(
                'initial_C mouth_C loss_J available_water'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#oral40,'):
            snapshots[-1].setdefault('_oral',[]).append(list(map(float,line.split(',')[1:])))
        elif line.startswith('#flow37,'):
            snapshots[-1]['parts'][-1]['flow37']=dict(zip(
                'salt_in salt_out sugar_in sugar_out glu_in glu_out gelatin'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#umami37,'):
            snapshots[-1]['parts'][-1]['umami_mg']=dict(zip(
                ('glu','imp','gmp'),map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#water36,'):
            snapshots[-1]['parts'][-1]['water36']=dict(zip(
                'bound held free incoming outgoing kPa myosin collagen_group actin'.split(),
                map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#tissue413,'):
            _,profile,mg,initial,*basis=line.split(',')
            snapshots[-1]['parts'][-1]['tissue413']=dict(profile=profile,loss_pct=100*float(mg)/int(initial),
                basis=[100*float(x)/int(initial) for x in basis])
        elif line.startswith('#dose,'):
            snapshots[-1]['parts'][-1]['thermal']['dose']=list(map(float,line.split(',')[1:]))
        elif line.startswith('#fiber,'):
            snapshots[-1]['parts'][-1]['shape'].update(zip(
                ('axis','cross','along','area_scale'),map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#shape,'):
            part=snapshots[-1]['parts'][-1]
            part['shape']=dict(zip(('scale','mm','footprint_mm2','initial_mg'),
                                   map(float,line.split(',')[1:]),strict=True))
        elif line.startswith('#cut,'):
            _,face,*raw=line.split(',')
            part=snapshots[-1]['parts'][-1]
            part['cut']=dict(zip(('at_s','mid_C','drip_mg','vapor_mg','pan_J'),map(float,raw),strict=True),
                             face=face,face_C=part['core_C'])
        elif line.startswith('#cell,'):
            raw=line.split(',')[1:]
            cell=dict(mg=dict(zip(COMPONENTS,map(int,raw[:7]),strict=True)))
            cell.update(zip(('C','gel','den','soft','ice_mg'),map(float,raw[7:]),strict=True))
            snapshots[-1]['parts'][-1].setdefault('cells',[]).append(cell)
        elif line.startswith('#matter,'):
            raw=line.split(',')[1:]
            values=list(map(int,raw[:14]))
            part=snapshots[-1]['parts'][-1]
            part['shell_gel'],part['core_gel'],part['ice_mg']=map(float,raw[14:])
            for i,name in enumerate(('shell_mg','core_mg')):
                part[name]=dict(zip(COMPONENTS,values[i::2],strict=True))
        elif line.startswith('#point,'):
            snapshots[-1]['pan']['trace'].append(list(map(float, line.split(',')[1:])))
        elif line.startswith('#part,'):
            _, token, *values = line.split(',')
            part = dict(zip(PART_FIELDS, map(float, values), strict=True))
            snapshots[-1]['parts'].append(dict(token=token, **part))
        else:
            data.append(line)
    return engine.series('\n'.join(data)), iter(snapshots)


def aroma_scenarios(parts, bite):
    """Sensitivity analysis. Marker units per bite, independent of taste scores."""
    for marker in ('pepper', 'basil', 'clove', 'cinnamon'):
        total = sum(p[marker] for p in parts)
        if not total:
            continue
        for ratio in (1, 10):
            oil = 0.
            for p in parts:
                fat = ratio*p['fat_mg']
                oil += p[marker]*fat/max(1, fat+p['water_mg'])
            dose = 6.2 / max(6.2, sum(p['mass_mg'] for p in parts)/1000)
            retained, mobile = oil*dose, (total-oil)*dose
            start = retained+mobile
            nose = vent = last = 0.
            for sample in bite:
                dt = sample['sec']-last
                last = sample['sec']
                transfer = retained*(-math.expm1(-dt/30))
                released = mobile*(-math.expm1(-dt/8))
                lost = nose*(-math.expm1(-dt/3))
                if sample['stage'] == 'after':
                    transfer = released = 0.
                retained -= transfer
                mobile += transfer-released
                nose += released-lost
                vent += lost
                assert abs(start-retained-mobile-nose-vent) < 1e-8
                sample[f'{marker}_K{ratio}'] = nose
            yield dict(marker=marker, ratio=ratio, oil_fraction=oil/total, dose=start,
                       retained=retained+mobile, nose=nose, vent=vent)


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
    if not rice:
        candidate('鶏スープ', {'鶏肉を加熱': h['chicken'] > 0, '水を添加': m['water'] > 0,
                          '水分80%以上': wet >= .80, '煮込み': h['simmer'] > 0}, {})
        candidate('じゃがいものソテー', {'じゃがいも主体': m['potato'] > sum(m.values())/2,
                          '油で高温加熱': h['saute'] >= 15}, {})
        candidate('炒り卵', {'卵主体': m['egg'] > sum(m.values())/2, '攪拌加熱': h['scramble'] > 0,
                          'タンパク質変性': r['denatured'] > .6}, {})
    if m['yogurt'] > sum(m.values())/2:
        candidate('ヨーグルト状', {'乳酸あり': r['lactic_mg'] > 0, '酸凝固': r['acidGel'] > .5}, {})
    options.sort(key=lambda x: -x['points'])
    fallback = '＋'.join(k for k, _ in m.most_common(3))
    if m['rice'] and h['stir_dry'] >= 15 and not options:
        labels = [name for key, name in [('chicken','鶏肉'),('egg','卵')] if h[key] > 0]
        fallback = ('と'.join(labels)+'の' if labels else '')+'炒めご飯'
    title = options[0]['name'] if options and (len(options)==1 or
            options[0]['points'] > options[1]['points']) else fallback
    return title, options


def compact_pan(trial):
    """Coalesce equal additions within a batch. Legacy mode merges solids only."""
    if not trial.pan:
        return trial
    out = Trial()
    out.pan = trial.pan
    out.layers = trial.layers
    out.cells = trial.cells
    out.shrink = trial.shrink
    out.fiber = trial.fiber
    out.water36 = trial.water36
    out.flow37 = trial.flow37
    out.covered37 = trial.covered37
    out.meal40 = trial.meal40
    out.zones=trial.zones
    out.spatial=trial.spatial
    out.auto406=trial.auto406
    out.source,out.features=trial.source,trial.features
    out.broth = trial.broth
    seen = {}
    for op,key,g,t in trial:
        if op != 'add':
            seen.clear()
        elif (trial.layers or thickness(key)) and not (trial.spatial and not trial.auto406 and thickness(key)):
            prior = seen.get((key,t))
            if prior is not None:
                mg = int(out[prior][2]*1000+.5) + int(g*1000+.5)
                if mg <= 100000000:
                    out[prior] = ('add',key,mg/1000,t)
                    continue
            seen[key,t] = len(out)
        out.append((op,key,g,t))
    return out


def audit_phase(phase):
    actual=Counter(water=phase['vapor_mg'])
    stored=0.
    cp=dict(zip(COMPONENTS,(.00418,.002,.0017,.00145,.00145,.00145,.00145)))
    for p in phase['parts']:
        shell,core=p['shell_mg'],p['core_mg']
        if sum(shell.values())+sum(core.values())!=p['mass_mg']:
            raise RuntimeError('食材群と各成分の質量が一致しません')
        ts,tc=p['shell_C'],p['core_C']
        if 'thermal' in p:
            profile=p['thermal']['temperatures']
            if ts!=profile[-1] or p.get('cut',{}).get('face_C',tc)!=profile[0]:
                raise RuntimeError('表面または中心温度と多層データが一致しません')
            tc=math.fsum(profile[:-1])/(len(profile)-1)
        if 'water36' in p:
            w=p['water36']
            if min(w.values())<0 or w['bound']+w['held']+w['free']!=shell['water']+core['water']:
                raise RuntimeError('水分区分の収支が一致しません')
        if 'cells' in p:
            cells=p['cells']
            if len(cells)!=int(p['thermal']['layers']) or [x['C'] for x in cells]!=profile:
                raise RuntimeError('層数または温度分布が一致しません')
            for x in cells:
                if min(x['mg'].values())<0 or not all(0<=x[k]<=1 for k in ('gel','den','soft')):
                    raise RuntimeError('層の質量または反応率が範囲外です')
            for group,zone,side in ((cells[:-1],core,'core'),(cells[-1:],shell,'shell')):
                if any(sum(x['mg'][k] for x in group)!=zone[k] for k in COMPONENTS):
                    raise RuntimeError('層と領域の成分量が一致しません')
                for key,mat in (('gel','starch'),('den','protein')):
                    value=sum(x[key]*x['mg'][mat] for x in group)
                    if abs(value-zone[mat]*p[side+'_'+key])>1e-6:
                        raise RuntimeError('層と領域の組織状態が一致しません')
            def cap(x):
                return math.fsum(mg*cp[k] for k,mg in x['mg'].items())
            tc=math.fsum(x['C']*cap(x) for x in cells[:-1])/sum(map(cap,cells[:-1]))
            if abs(sum(x['ice_mg'] for x in cells)-p['ice_mg'])>1e-6:
                raise RuntimeError('氷の質量が一致しません')
        p['core_mean_C']=tc
        for zone,temp,gel in ((shell,ts,p['shell_gel']),(core,tc,p['core_gel'])):
            stored+=temp*math.fsum(cp[k]*mg for k,mg in zone.items())+.009*zone['starch']*gel
        stored-=.33355*p['ice_mg']
        actual.update(shell)
        actual.update(core)
    if any(actual[k]!=mg for k,mg in phase['input_mg'].items()):
        raise RuntimeError('成分ごとの収支が一致しません')
    pan=phase['pan']
    stored+=sum(x['latent_J'] for x in phase.get('pockets',{}).values())
    pan['projection_error_J']=stored-pan['stored_J']
    if not abs(pan['projection_error_J'])<.001:
        raise RuntimeError('温度分布から求めた熱量が一致しません')
    delta=pan['capacity_J_K']*(pan['temp_C']-pan['config'][1])
    error=pan['fresh_J']+pan['input_J']-pan['loss_J']-delta-pan['stored_J']-pan['vapor_J']
    if not abs(error)<.001:
        raise RuntimeError('熱収支が一致しません')


def yield_diagnostic(part,grid,stages):
    """Estimate exudate in a closed bag. Never modify the cell ledger."""
    th=part['thermal']
    if not stages or grid[0]!=1 or len(set(s[2:] for s in stages))!=1:
        return
    temp=stages[0][2]
    seconds=math.fsum(s[1] for s in stages)
    key=part['inputs'][0]
    lo,hi,base,slope=th['dose']
    if key=='chicken' and 60<=temp<=70 and 3600<=seconds<=10800:
        th['bag_loss_pct']=13.601139989196973*lo+12.37597474646407*hi
    if key in ('pork','jp11127') and grid[1]==10 and 50<=temp<=60 and 43200<=seconds<=86400:
        th['bag_loss_pct']=14.500000310606*base+7.200000093752823*slope


def run(text, pieces=False, compact=False, *, trace411=False, calibrated411=False, tissue413=False,carry414=None):
    trials = parse(text)
    if (trace411 or calibrated411) and any(not t.auto406 or not t.meal40 or t.broth for t in trials):
        raise ValueError('trace411 requires auto meal without broth filtering')
    if not trace411:
        trials = [compact_pan(t) if compact or t.layers else t for t in trials]
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp)/'lab.mouth'
        path.write_text('\n'.join(compile_trials(trials, pieces, trace411, calibrated411,tissue413,carry414)))
        groups, snapshots = split_output(engine.physics(path, kitchen=True))
    requested = pieces
    for i, trial in enumerate(trials):
        pieces = requested or trial.pan is not None or trial.grid is not None
        m, h = Counter(), Counter()
        last_hot = 0.
        previous = {}
        run_key = None
        phase = {}
        tracer_total = None
        liquid = []
        total = 0
        for j, action in enumerate(trial):
            name, _, rows = next(groups)
            if name != f'run{i}':
                raise RuntimeError('unexpected trial order')
            r = rows[0]
            op, a, b, c = action
            hot = r['hot_s'] - last_hot
            last_hot = r['hot_s']
            if pieces:
                phase = next(snapshots)
                exposure = Counter()
                if op == 'add':
                    total += int(b*1000+.5)
                    if not trial.grid and not thickness(a) and not (trial.flow37 and a=="kelp"):
                        liquid.append(a)
                if op in ('layer','under'):
                    total+=sum(int(g*1000+.5) for key,g in c)
                # Re-evaluate a continuous firing interval from its true start.
                # Inspection points must not change the recipe history.
                if op == 'fire':
                    if run_key != (b,c):
                        prior_history, prior_clocks = h.copy(), previous.copy()
                    else:
                        h, previous = prior_history.copy(), prior_clocks.copy()
                    run_key = (b,c)
                else:
                    run_key = None
                for part in phase['parts']:
                    token = part['token']
                    keys = liquid if token == 'main' else [trial[int(token[1:].split("_")[0])][1]]
                    if token!='main':
                        source=trial[int(token[1:].split('_')[0])]
                        if source[0] in ('layer','under'):
                            keys=[k for k,g in source[3]]
                    part['inputs'] = keys.copy()
                    if trial.grid and 'thermal' in part:
                        start=int(token[1:])+1
                        yield_diagnostic(part,trial.grid,[s for s in trial[start:j+1] if s[0]=='env'])
                    delta = part['hot_s'] - previous.get(token, 0)
                    fried = part['fry_s'] - previous.get(token+'f', 0)
                    previous[token+'f'] = part['fry_s']
                    previous[token] = part['hot_s']
                    if trial.meal40 and keys and ROLES.get(keys[0],keys[0]) in ('rice','grain'):
                        now=part['matrix']['simmer_s']
                        exposure['rice_simmer']=max(exposure['rice_simmer'],now-previous.get(token+'s',0))
                        previous[token+'s']=now
                    for key in keys:
                        role = ROLES.get(key, key)
                        exposure[role+'_fry'] = max(exposure[role+'_fry'], fried)
                        exposure[role] = max(exposure[role], delta)
                if trial.pan:
                    phase['pan']['config'] = trial.pan
                    phase['pan']['layers'] = trial.layers
                    for part in phase['parts']:
                        if 'thermal' in part:
                            th=part['thermal']
                            th['direct_pan_J']=th.pop('energy_J')
                            if 'shape' in part:
                                g=part['shape']
                                if abs(g['mm']*g['footprint_mm2']-part['mass_mg'])>1e-5:
                                    raise ValueError('形状と質量が一致しません')
                                if 'axis' in g and abs(g['area_scale']*g['scale']-part['mass_mg']/g['initial_mg'])>1e-10:
                                    raise ValueError('異方性の体積比が一致しません')
                                th['diameter_mm']=part['mm']=g['mm']
                            if 'cut' in part:
                                part['core_C']=part['cut']['mid_C']
                                th['diameter_mm']=part['mm']
                                th['face_t90_s']=th.pop('t90_s')
                            if op in ('add','cut','press','toss','place'):
                                th['trace']=[]
                    audit_phase(phase)
                    if trial.meal40:
                        src=phase['source403']
                        if trial.auto406:
                            cycle=phase['cycle']
                            if (cycle['emitted_mg']-cycle['condensed_mg']!=phase['vapor_mg']
                                or sum(p['condensed_mg'] for p in phase['parts'])!=cycle['condensed_mg']):
                                raise ValueError('凝縮水の収支が一致しません')
                        if trial.zones:
                            z=phase['zones']
                            mean=(z['centre_C']+3*z['mid_C']+5*z['rim_C'])/9
                            total_vapor=z['trapped_mg']+z['escaped_mg']+src['plume_mg']
                            if abs(mean-phase['pan']['temp_C'])>1e-6 or abs(total_vapor-phase['vapor_mg'])>1e-6 or min(z['trapped_mg'],z['escaped_mg'])<-.000001:
                                raise ValueError('鍋温度または気相の収支が一致しません')
                        if abs(src['gross_J']-src['rejected_J']-phase['pan']['input_J'])>.001 or not 0<=src['plume_mg']<=phase['vapor_mg']:
                            raise ValueError('熱源・蒸気の収支が一致しません')
                    if trial.flow37:
                        totals=[math.fsum(p['umami_mg'][key] for p in phase['parts'])
                                for key in ('glu','imp','gmp')]
                        if op not in ('add','layer','under') and tracer_total is not None and any(
                                not math.isclose(x,y,abs_tol=1e-7,rel_tol=1e-9)
                                for x,y in zip(totals,tracer_total,strict=True)):
                            raise RuntimeError('うま味指標の収支が一致しません')
                        tracer_total=totals
                if r['mass_mg'] + phase['vapor_mg'] != total:
                    raise RuntimeError('鍋の質量が一致しません')
                hot = max(exposure['rice'], exposure['grain'])
            if op == 'add':
                m[ROLES.get(a, a)] += b
            elif op in ('layer','under'):
                for key,g in c:
                    m[ROLES.get(key,key)]+=g
            elif op in ('heat', 'fire'):
                frying = hot
                if op == 'fire':
                    pan = phase['pan']
                    b = pan['temp_C']
                    frying = min(exposure.get('rice_fry', 0) + exposure.get('grain_fry', 0), hot)
                for key in ('egg', 'chicken', 'ketchup'):
                    if m[key]:
                        h[key] += exposure[key] if pieces else hot
                if 85 <= b <= 120 and m['water']:
                    h['simmer'] += exposure['chicken'] if pieces else hot if m['chicken'] else 0
                if b >= 145 and m['oil'] and m['potato']:
                    h['saute'] += exposure['potato'] if pieces else hot
                if c >= .3 and m['egg']:
                    h['scramble'] += exposure['egg'] if pieces else hot
                if op=='fire' and c>=.3 and r['fat']>.018 and r['water']<.75 and phase['vapor_mg']>0:
                    h['stir_dry'] += hot
                if hot > 0 and (m['rice'] or m['grain']):
                    if (op == 'fire' or b >= 145) and c >= .3 and r['fat'] > .018 and r['water'] < .75:
                        h['fry'] += frying
                        if m['grain'] and not m['water'] and (m['oil'] or (trial.meal40 and m['butter'])):
                            h['toast'] += frying
                    boiled=exposure['rice_simmer'] if trial.meal40 else hot if 85<=b<=120 else 0
                    if boiled>0 and m['water']:
                        h['boil'] += boiled
                        if h['toast'] >= 15:
                            h['pilaf'] += boiled
                            h['fry'] = 0  # reset the earlier sauté once rice starts simmering
                    if b <= 120 and c < .3:
                        h['gentle'] += hot
            title, options = classify(m, h, r)
            if phase.get('links'):
                from structure407 import recognize
                structural=recognize(phase)
                if structural:
                    title=structural[0]['name']
                    options=structural+options
            result = dict(trial=i+1, step=j+1, action=action, title=title,
                          candidates=options, state=r, **phase)
            if j == len(trial)-1:
                if trial.meal40:
                    from meal40 import finish
                    if trial.broth:
                        label,_,rows=next(groups)
                        if label!=name:
                            raise RuntimeError('serving mismatch')
                    finish(result,rows,engine,trial.broth)
                    if result.get('surfaces') and not trial.broth:
                        from oral408 import eat
                        result['structured_meal']=eat(result)
                        for action,lift,force,_ in trial:
                            if action=='dynamics409':
                                from oral409 import eat as dynamic_eat
                                result['oral409']=dynamic_eat(result,lift,force)
                else:
                    result['bite'] = list(engine.release(rows))
                if pieces:
                    served=[p for p in phase['parts'] if not trial.broth or p['token']=='main']
                    result['aroma'] = list(aroma_scenarios(served, result['bite']))
            yield result


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', nargs='?', type=Path)
    parser.add_argument('--find')
    parser.add_argument('--compact', action='store_true')
    parser.add_argument('--pieces', action='store_true')
    parser.add_argument('--json', action='store_true')
    args = parser.parse_args()
    if args.find:
        for k, food in FOODS.items():
            if args.find in k or args.find in food.get('name', ''):
                print(k, food.get('name', ''), food.get('coverage', ''))
    else:
        try:
            results = list(run(args.source.read_text() if args.source else sys.stdin.read(), args.pieces, args.compact))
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

                if 'pan' in item:
                    pan = item['pan']
                    print(f"  収支差 {pan['residual_J']:.3e} J 蒸発 {item['vapor_mg']} mg")
                    print(f"  鍋 {pan['temp_C']:.1f}℃ 食材への正味伝熱 {pan['food_J']/1000:.2f} kJ")
                for part in item.get('parts', []):
                    print(' ', '+'.join(part['inputs']) or '肉汁',
                          f"{part['mass_mg']/1000:.3f}g 表面{part['shell_C']:.1f}℃ "
                          f"中心{part['core_C']:.1f}℃ 被覆{part['coat']:.1%}")
                    if 'cut' in part:
                        cut=part['cut']
                        print(f"    切り口 {cut['face_C']:.2f}℃　半片中央 {cut['mid_C']:.2f}℃　流出 {cut['drip_mg']:.0f}mg")
                    if 'thermal' in part:
                        th=part['thermal']
                        if 'cut' in part:
                            continue
                        print(f"    {th['layers']:.0f}層 拡散率 {th['alpha_mm2_s']:.4f} mm²/s",
                              f"中心90℃ {th['t90_s']/60:.2f}分" if th['t90_s']>=0 else '中心90℃未到達')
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


def serve_batch(plans):
    """Cook each distinct script once. Fork detached plates for independent service paths."""
    from service410 import serve
    plans=list(plans)
    scripts=list(dict.fromkeys(p[0] for p in plans))
    if not scripts:
        return []
    trials=[compact_pan(t) for t in parse('\n---\n'.join(scripts))]
    cooked=[x for x in run('\n---\n'.join(scripts)) if 'meal' in x]
    cache=dict(zip(scripts,zip(cooked,trials,strict=True),strict=True))
    plates=[serve(*cache[s],stages,shape,variation) for s,shape,variation,stages in plans]
    from service410 import sensory
    sensory(plates)
    return plates


def trace_batch(plans,*,calibrated=True,side=None,enzyme=0.,tissue413=False,carry414=None):
    """(script, shape, thickness variation, service phases[, gel setting temperature])."""
    if carry414 is not None and side is None:raise ValueError('broth requires spatial serving')
    from inventory411 import Graph,java_bolus
    from service410 import serve,sensory
    plans=list(plans)
    scripts=list(dict.fromkeys(p[0] for p in plans)) if carry414 is None else [p[0] for p in plans]
    if not scripts:return []
    text='\n---\n'.join(scripts)
    cache={}
    i=0
    for r in run(text,trace411=True,calibrated411=calibrated,tissue413=tissue413,carry414=carry414):
        graph=Graph(r)
        if 'meal' in r:
            cache[scripts[i] if carry414 is None else i]=r
            i+=1
    answers=[]
    for j,(s,shape,variation,stages,*setting) in enumerate(plans):
        if len(setting)>1 or setting and not 0<=setting[0]<=35:raise ValueError('setting temperature')
        r=cache[s if carry414 is None else j]
        if side is None:
            if enzyme:raise ValueError('enzyme requires spatial mode')
            graph=Graph(r)
        else:
            from spatial412 import Spatial
            graph=Spatial(r,side,enzyme)
        cooked=graph.nodes
        plate=serve(r,parse(s)[0],stages,shape,variation,graph=graph,
                    setting=setting[0] if setting else 20.56 if calibrated else 22.)
        plate.update(graph=graph,cooked=cooked)
        answers.append(plate)
    if any(not x['meal']['bites'] for x in answers):
        raise ValueError('no plated solids: main is reserved for cooking medium')
    sensory(answers)
    java_bolus(answers)
    return answers
