"""Propagate +/- one reported shear SD as scenarios, not prediction intervals."""
from unittest.mock import patch
from suite40 import batch
from dishes409 import dumpling
from validate35 import save
from oral409 import eat, shear


def evaluate():
    r=next(batch([('','',dumpling())]))[-1]
    rows=[]
    for ref in (17.96,19.64,21.32):
        def scaled(*args):
            return shear(*args)*ref/19.64
        for force in (10,20,24,26,30,40):
            with patch('oral409.shear',scaled):
                b=eat(r,3,force)['bites'][0]
            rows.append(dict(reference_N=ref,force_N=force,threshold_N=round(b['threshold_N'],3),
                             rupture_s=b['rupture_s'],peak_s=b['peak_s'],peak_mg=round(b['peak_mg'],2)))
    save('sensitivity409.csv',rows)


if __name__=='__main__':
    evaluate()
