import csv
import os
import unittest
import kitchen
from validate35 import ROOT,evaluate,final,slab


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Research(unittest.TestCase):
    def test_calibration(self):
        rows,*coef=evaluate()
        with (ROOT/'validation35.csv').open() as f:
            refs=list(csv.DictReader(f))
        for row,ref in zip(rows,refs,strict=True):
            self.assertEqual(row['condition'],ref['condition'])
            self.assertAlmostEqual(row['predicted'],float(ref['predicted']),places=4)
        for v,w in zip(coef,[13.601139989,12.375974746,14.500000311,7.200000095],strict=True):
            self.assertAlmostEqual(v,w,places=6)

    def test_bag(self):
        src=slab('chicken',60,1,25)
        a,b,c,d,e=final([src,src.replace('env 3600','env 1800 60 95\nenv 1800'),
                         slab('pork',55,12,10),slab('pork',75,.5,10),
                         slab('chicken',60,1,25,95,64,1)])
        self.assertEqual(a['mass_mg'],140000)
        self.assertEqual(a['thermal']['dose'],b['thermal']['dose'])
        self.assertAlmostEqual(a['thermal']['bag_loss_pct'],5.9909,4)
        self.assertLess(abs(a['thermal']['bag_loss_pct']-e['thermal']['bag_loss_pct']),.1)
        self.assertAlmostEqual(c['thermal']['bag_loss_pct'],18.1,4)
        self.assertNotIn('bag_loss_pct',d['thermal'])

    def test_axes(self):
        src=(ROOT/'trials34.txt').read_text().split('---')[-1]
        plane=src.replace('shrink','plane')
        runs=[plane,src.replace('shrink','normal'),plane.replace('fire 30 900','fire 10 900 0.1\nfire 20 900'),
              plane.replace('16 cells','64 cells'),plane.replace('chicken','tofu')]
        rows=list(kitchen.run('\n---\n'.join(runs)))
        a,b,c,d,tofu=[r['parts'][1] for r in rows if 'bite' in r]
        self.assertNotIn('shape',tofu)
        self.assertNotEqual(a['mm'],b['mm'])
        self.assertEqual(a['cells'],c['cells'])
        self.assertEqual(a['shape'],c['shape'])
        self.assertLess(abs(a['core_C']-d['core_C']),1.5)
        for i,r in enumerate(rows):
            self.assertLess(abs(r['pan']['residual_J']),.0001)
            if r['action'][0]=='cut':
                x,y=rows[i-1]['parts'][1],r['parts'][1]
                self.assertEqual(x['mm'],2*y['mm'])
                self.assertEqual(x['cells'],y['cells'])
                if 'shape' in x:
                    self.assertAlmostEqual(2*x['shape']['footprint_mm2'],y['shape']['footprint_mm2'])

    def test_salt(self):
        src='pan iron 150 1 26 16 cells normal\nadd beef 140 8\nadd water 100 80\n'
        a,b=final([src+s+'fire 180 900 0.1' for s in ('','add salt 3\n')])
        self.assertGreater(b['salt_mg'],a['salt_mg'])
