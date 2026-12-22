import os
import unittest
from collections import Counter
from dishes408 import cases, pan
from kitchen import parse
from suite40 import batch


class Syntax(unittest.TestCase):
    def test_invalid(self):
        for bad in ('wrap 1 20 1 0 flour 1','wrap 1 20 2 8 flour 1','coat 1 20 flour','pour 2 10 water -2'):
            with self.assertRaises(ValueError):
                parse(pan+'layer 4 10 mince 30\n'+bad)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Surface(unittest.TestCase):
    def test_dishes(self):
        data=list(cases())
        base=data[6][-1]
        data.append(('再分割','標準',base.replace('fire 360 850 0','fire 180 850 0\nfire 180 850 0')))
        found={}
        for (name,v,_),steps in zip(data,batch(data),strict=True):
            r=steps[-1]
            found[name,v]=r
            self.assertLess(abs(r['pan']['residual_J']),.001)
            meal=r['structured_meal']
            total=Counter(meal['pan_mg'])
            total['water']+=r['vapor_mg']
            for b in meal['bites']:
                for x in b['pulses']:
                    self.assertGreaterEqual(min(x.values()),0)
                    total.update(x)
            self.assertEqual(total,Counter(r['input_mg']))
        for name in ('餃子','小籠包'):
            def surface(v):
                return found[name,v]['surfaces'][0]
            self.assertFalse(surface('標準')['broken'])
            self.assertTrue(surface('大判')['broken'])
            self.assertGreater(surface('隙間')['leak_mg'],surface('標準')['leak_mg'])
            self.assertLess(surface('皮不足')['cover'],1)
        for k in ('surfaces','structured_meal'):
            self.assertEqual(found['小籠包','標準'][k],found['再分割','標準'][k])
        def katsu(v):
            return found['カツ丼',v]
        self.assertLess(katsu('短時間')['surfaces'][1]['wick_mg'],katsu('長時間')['surfaces'][1]['wick_mg'])
        for v,n in [('標準',5),('剥離',1)]:
            self.assertEqual(len(katsu(v)['structured_meal']['bites'][0]['layers']),n)
