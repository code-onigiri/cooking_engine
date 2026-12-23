import unittest
import os
from stock414 import Broth,Stock,Tissue,extract,tag
from dishes414 import cases,evaluate


class Ledger(unittest.TestCase):
    def test_portion(self):
        s=Stock()
        s['water'][tag('w')]=51
        s['protein'][tag('p')]=49
        b=Broth(s,80).cool(3600)
        q=b.take(30)
        self.assertEqual(q.stock.mass(),30)
        self.assertEqual(b.stock.mass(),70)
        with self.assertRaises(ValueError):b.take(71)
        self.assertEqual(b.stock.mass(),70)
        with self.assertRaises(ValueError):list(q.commands('p',7,30))

    def test_reject(self):
        with self.assertRaises(ValueError):Tissue(-1,2,3,4,5,6).vector()
        with self.assertRaises(ValueError):extract([],dt=0)
        with self.assertRaises(ValueError):tag('bad name')


@unittest.skipUnless(os.getenv('JAVA_TEST'),'Java 21')
class Pipeline(unittest.TestCase):
    def test_time_resolution(self):
        plans=[list(cases())[7][1]]
        results=[extract(plans,dt)[0][2].stock.amount('protein') for dt in (1,5,10)]
        self.assertLessEqual(max(results)-min(results),3)

    def test_meal(self):
        rows,bites=evaluate()
        d={x['case']:x for x in rows}
        self.assertEqual(len(bites),128)
        self.assertTrue(all(x['error_mg']==0 for x in rows))
        self.assertGreater(d['gap']['spilled'],0)
        self.assertGreater(d['90C 8h']['melt'],d['early']['melt'])
        self.assertLess(d['thick']['taken'],d['90C 8h']['taken'])
        self.assertEqual(d['water']['taken'],0)
        self.assertGreater(d['mixed']['wall'],0)
        self.assertLess(d['brief chill']['gel_frac'],d['90C 8h']['gel_frac'])
