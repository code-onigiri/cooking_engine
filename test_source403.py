import os
import unittest
from kitchen import parse
from suite40 import batch
from trials403 import cases,rows
from split40 import split


class Syntax(unittest.TestCase):
    def test_source(self):
        for spec in ('ih 0','gas -1','coal 0','net 0 002','net nan','wood 2'):
            with self.assertRaises(ValueError):
                parse(f'pan aluminum 185 1.2 26 16 cells meal\nsource {spec}\nadd rice 30')


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Source(unittest.TestCase):
    def test_switches(self):
        r=list(rows())
        self.assertEqual(len(r),13)
        a,b,c,d,_,full,lift=r[:7]
        self.assertEqual(a['peak_cloud_mg'],0)
        self.assertGreater(b['peak_cloud_mg'],0)
        self.assertLess(c['vapor_mg'],a['vapor_mg'])
        self.assertLess(d['patch_C'],a['patch_C'])
        self.assertEqual(d['vapor_mg'],a['vapor_mg'])
        self.assertEqual(full['delivered_J']-lift['delivered_J'],81000)
        for x in r:
            self.assertLessEqual(abs(x['gross_J']-x['delivered_J']-x['rejected_J']),1)

    def test_split(self):
        n,c,s=list(cases())[8]
        x,y=[g[-1] for g in batch([(n,c,s),(n,c,'\n'.join(split(s)))])]
        for k in ('meal','bite','source403','parts'):
            if k=='parts':
                self.assertEqual([p['matrix'] for p in x[k]],[p['matrix'] for p in y[k]])
            else:
                self.assertEqual(x[k],y[k])
