"""Check the approximation cost of grouping repeat portions before heating."""
import csv
from kitchen import engine, run, compact_pan, parse


def compare():
    source=[]
    for count in (2,8,32):
        portions = ('add rice '+str(360/count)+'\nadd chicken '+str(140/count)+'\n')*(count//2)
        text='pan iron 185 1.2 26\nadd oil 12\nadd egg 50\n'+portions+'fire 75 1600 .85'
        trial=compact_pan(parse(text)[0])
        compact='pan iron 185 1.2 26\n'+'\n'.join(' '.join(map(str,x)) for x in trial)
        source.extend([text,compact])
    rows=[x for x in run('\n---\n'.join(source)) if 'bite' in x]
    for j,x in enumerate(rows):
        parts=x['parts']
        rice=[p for p in parts if p['inputs']==['rice']]
        meat=[p for p in parts if p['inputs']==['chicken']]
        def avg(group,key):
            return sum(p['mass_mg']*p[key] for p in group)/sum(p['mass_mg'] for p in group)
        yield dict(requested=(2,8,32)[j//2],compact=j%2,solids=len(parts)-1,
                   vapor_mg=x['vapor_mg'],pan_C=round(x['pan']['temp_C'],4),
                   meat_C=round(avg(meat,'core_C'),4),rice_coat=round(avg(rice,'coat'),5))


if __name__=='__main__':
    rows=list(compare())
    with (engine.ROOT/'compact30.csv').open('w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)
