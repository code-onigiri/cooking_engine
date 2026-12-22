from plate40 import consume
from suite40 import batch,menu
from validate35 import save

def compare():
    for name,c,s in menu():
        if name not in ('バターピラフ','牛ステーキ','卵チャーハン','肉じゃが'):
            continue
        tests=[]
        for mm in (2,3,4):
            for shape,ratio in [('flat','0.1111111111111111 0.3333333333333333'),('ring','.07 .78')]:
                tests.append((name,c,s.replace('\n',f'\nzones {mm} {ratio}\n',1)))
        for (_,_,script),steps in zip(tests,batch(tests),strict=True):
            r=steps[-1]
            _,mm,centre,_=script.splitlines()[1].split()
            bites,_,stock=consume(r['meal'])
            for k,mg in r['input_mg'].items():
                assert mg==stock[k]+r['meal']['withheld_mg'][k]+(r['vapor_mg'] if k=='water' else 0)
            yield dict(name=name,mm=mm,shape='ring' if centre=='.07' else 'flat',vapor_mg=r['vapor_mg'],
                       temp_C=round(r['state']['temp'],3),peak_C=round(r['zones']['peak_C'],3),bites=bites)
if __name__=='__main__':
    save('sensitivity404.csv',list(compare()))
