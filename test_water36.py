import os
import unittest
from copy import deepcopy
from kitchen import engine,run,parse,audit_phase

SRC=(engine.ROOT/'trials36.txt').read_text()


class Input(unittest.TestCase):
    def test_invalid(self):
        for mode,p in [('water','nan'),('water','-1'),('water','101'),('plane','1')]:
            with self.assertRaises(ValueError):
                parse(f'pan iron 20 1 26 16 cells {mode}\nadd tofu 100\npress {p}')


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Hydration(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        tofu=SRC.split('---')[0]
        extra=[tofu.replace('fire 120 0 0','fire 60 0 0\nfire 60 0 0'),
               tofu.replace('16 cells','64 cells'),
               'pan iron 20 1 26 16 cells water\nadd grain 100\nfire 60 0 0']
        cls.rows=list(run(SRC+'---\n'+'\n---\n'.join(extra)))
        cls.ends=[r['parts'][-1] for r in cls.rows if 'bite' in r]

    def test_pressure(self):
        tofu,chicken=self.ends[:2]
        for p in (tofu,chicken):
            w=p['water36']
            self.assertGreater(w['outgoing'],w['incoming'])
            self.assertGreater(w['incoming'],0)
        self.assertEqual(self.ends[7]['water36']['outgoing'],0)
        self.assertEqual(self.ends[8]['cells'],tofu['cells'])
        self.assertEqual(self.ends[8]['water36'],tofu['water36'])
        self.assertLess(abs(self.ends[9]['water_mg']-tofu['water_mg']),100)

    def test_osmosis(self):
        a,b=self.ends[2:4]
        self.assertGreater(b['salt_mg'],a['salt_mg'])
        self.assertGreater(a['water_mg'],b['water_mg'])

    def test_rice(self):
        a=self.ends[4]
        self.assertLess(abs(a['water_mg']-14900-23000),1500)
        self.assertEqual(self.ends[10]['water36']['incoming'],0)

    def test_ledger(self):
        for r in self.rows:
            self.assertLess(abs(r['pan']['residual_J']),.001)
            p=r['parts'][-1]
            w=p['water36']
            self.assertEqual(p['water_mg'],sum(w[x] for x in ('bound','free','held')))
            if r['trial'] in (1,2,3,4,5,7,8,9,10):
                initial={1:86000,2:74600,3:90100,4:90100,5:14900,7:14900,
                         8:86000,9:86000,10:86000}[r['trial']]
                self.assertEqual(p['water_mg'],initial+w['incoming']-w['outgoing'])
        trial=deepcopy(self.rows[-1])
        trial['parts'][-1]['water36']['held']+=1
        with self.assertRaises(RuntimeError):
            audit_phase(trial)

    def test_proteins(self):
        meat=self.ends[5]['water36']
        self.assertGreater(meat['myosin'],meat['collagen_group'])
        self.assertGreater(meat['collagen_group'],meat['actin'])
        self.assertGreater(meat['actin'],0)
        self.assertEqual(self.ends[4]['water36']['myosin'],0)
