"""Product-held-out validation. Never ship individual panel records."""
import hashlib, sys, urllib.request, pathlib, json
import rdata, xlrd, pandas as pd, numpy as np

def fetch(key,url,sha):
    f=pathlib.Path(sys.argv[1] if len(sys.argv)>1 else '.cache')/key
    f.parent.mkdir(exist_ok=True,parents=True)
    if not f.exists():
        f.write_bytes(urllib.request.urlopen(url,timeout=90).read())
    if hashlib.sha256(f.read_bytes()).hexdigest()!=sha:
        raise ValueError(f'Upstream file changed: {key}')
    return f

def validate(name, df, product, target, features):
    print(name,len(df),'rows',df[target].count(),'ratings',df[product].nunique(),'products')
    means=df.groupby(product,observed=True)[[target,*features]].mean().dropna()
    errors=[]
    for idx,row in means.iterrows():
        train=means.drop(idx)
        x=train[features].to_numpy(dtype=float)
        y=train[target].to_numpy(dtype=float)
        center=x.mean(0)
        scale=np.maximum(x.std(0),1e-8)
        x=(x-center)/scale
        # Ridge, unit penalty, intercept unpenalised.
        beta=np.linalg.solve(x.T@x+np.eye(len(features)),x.T@(y-y.mean()))
        pred=y.mean()+(row[features].to_numpy(dtype=float)-center)/scale@beta
        errors.append([abs(row[target]-y.mean()),abs(row[target]-pred)])
    base,model=np.mean(errors,axis=0)
    print('mean vs ridge MAE',np.round([base,model],4))
    x=means[features].to_numpy(dtype=float)
    y=means[target].to_numpy(dtype=float)
    z=(x-x.mean(0))/x.std(0)
    w=np.linalg.solve(z.T@z+np.eye(len(features)),z.T@(y-y.mean()))/x.std(0)
    return dict(features=features,weights=w.tolist(),intercept=float(y.mean()-x.mean(0)@w),
                lo=x.min(0).tolist(),hi=x.max(0).tolist(),beats_mean=bool(model<base))

if __name__=='__main__':
    f=fetch('c.rda','https://raw.githubusercontent.com/cran/lmerTest/master/data/carrots.rda','a7ddf99f47d31d40198b71bf908effa8a95549decd50191570b15546bcff3a04')
    d=rdata.read_rda(f)['carrots']
    carrot=validate('carrot',d,'Product','Preference',['Sweetness','Bitter','Crisp'])
    f=fetch('fried.xls','https://sensometric.org/resources/Documents/DataSets/MPASSP2007/Fried%20Mozarella%20Cheese%20Sticks.xls','c4d79284f452d470d906edcea427879429a8aa996999a72c33a71c2512f866f6')
    sh=xlrd.open_workbook(str(f)).sheet_by_index(0)
    df=pd.DataFrame([sh.row_values(i)[:6] for i in range(1,sh.nrows)],columns=sh.row_values(0)[:6]).apply(pd.to_numeric,errors='coerce')
    info=pd.DataFrame([sh.row_values(i)[8:] for i in range(1,9)],columns=sh.row_values(0)[8:])
    scores=df.merge(info,on='Prod ID',validate='many_to_one')
    cheese=validate('mozzarella',scores,'Prod ID','Overall',['Crispiness','Hardness','Moisturerelease','salt'])
    print('chews to swallow',info.chewstoswallow.mean())
    pathlib.Path('panels.json').write_text(json.dumps({'carrot':carrot,'mozzarella':cheese},indent=2)+'\n')
