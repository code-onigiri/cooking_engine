import csv
import unittest
from pathlib import Path
from shape422 import shape,verify
from reuse422 import ingredient,initial_ice
from parcel415 import Parcel


class ShapeTest(unittest.TestCase):
    def test_operations(self):
        p=ingredient('input',[('milk',20000),('sugar',2500)])
        p.cells[p.face].reacted=2
        p.cells[p.face].malt=100
        q=p
        for op in ('cut','fold','mince','knead','mash'):
            q=shape(q,op)
            verify(p,q)
        self.assertEqual(len(q.cells),2)

    def test_ice(self):
        p=ingredient('ice',[('jp13042',50000)],-18)
        c=p.cells[p.face]
        c.ice=initial_ice(c)
        before=c.ice
        q=Parcel.load(p.save())
        b=q.take(13000)
        self.assertAlmostEqual(before,q.cells[q.face].ice+b.cells[b.face].ice)
        with self.assertRaises(ValueError):shape(q,'fold')

    def test_trials(self):
        with Path(__file__).with_name('cluster422.csv').open() as f:sites=list(csv.DictReader(f))
        self.assertEqual([sum(int(s['ruptured']) for s in sites if s['case']==k) for k in '012'],[0,1,3])
        with Path(__file__).with_name('reuse422.csv').open() as f:rows=list(csv.DictReader(f))
        ice=[float(r['ice_mg']) for r in rows if r['case']=='ice']
        self.assertTrue(all(a>b for a,b in zip(ice,ice[1:])))
        for r in rows:self.assertEqual(int(r['before'])+int(r['oil']),int(r['after'])+int(r['vapor']))
