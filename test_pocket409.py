import os
import unittest
from collections import Counter
from dishes409 import dumpling,trajectory,batch
from kitchen import parse
from oral409 import shear


class Reference(unittest.TestCase):
    def test_shear_anchor(self):
        self.assertAlmostEqual(shear(1,1,0),19.64)

    def test_force_range(self):
        for k in [dict(lift=-1),dict(bite=0),dict(mode='bad')]:
            with self.assertRaises(ValueError):
                parse(dumpling(**k))


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Pocket(unittest.TestCase):
    def test_phases(self):
        scripts=[trajectory(),dumpling(),dumpling(lift=35),dumpling(bite=10),
                 dumpling(stock='stock409',seconds=60),dumpling(seconds=60),dumpling(seal=.45)]
        runs=list(batch([('','',s) for s in scripts]))
        self.assertEqual(runs[0][-1]['oral409'],runs[1][-1]['oral409'])
        melt=[next(iter(r['pockets'].values()))['melt'] for r in runs[0][-12:]]
        self.assertEqual(melt,sorted(melt))
        self.assertEqual((melt[0],melt[-1]),(0,1))
        self.assertTrue(any(0<x<1 for x in melt))
        for steps in runs:
            r=steps[-1]
            p=next(iter(r['pockets'].values()))
            self.assertLessEqual(p['retained_mg']+p['leaked_mg'],p['initial_mg']+1e-6)
            self.assertLess(abs(r['pan']['residual_J']),.001)
            m=r['oral409']
            total=Counter(m['pan_mg'])
            total.update(m['flakes_mg'])
            total['water']+=r['vapor_mg']
            for b in m['bites']:
                total.update(b['food_mg'])
                total.update(b['spill_mg'])
                end=b['samples'][-1]
                self.assertEqual(end['stage'],'auto')
                self.assertEqual(sum(b['bolus_mg'].values()),sum(b['food_mg'].values())+end['saliva_mg'])
                self.assertAlmostEqual(b['liquid_mg'],end['released_mg']+b['spill_mg']['water']+b['residual_mg'],delta=.001)
            self.assertEqual(total,Counter(r['input_mg']))
        _,base,lift,weak,liquid,cold,gap=[s[-1]['oral409']['bites'][0] for s in runs]
        self.assertEqual(lift['event'],'lift')
        self.assertGreater(lift['spill_mg']['water'],0)
        self.assertGreater(weak['rupture_s'],base['rupture_s'])
        self.assertGreater(liquid['liquid_mg'],cold['liquid_mg'])
        self.assertGreater(base['peak_mg'],gap['peak_mg'])
        self.assertEqual(base['peak_s'],base['rupture_s'])
        self.assertTrue(all(x['released_mg']==0 for x in base['samples'] if x['sec']<base['rupture_s']))
