import os
import unittest
from kitchen import engine,parse,run

SRC=(engine.ROOT/'trials37.txt').read_text()


class Syntax(unittest.TestCase):
    def test_lid(self):
        self.assertTrue(parse(SRC)[0].covered37)
        with self.assertRaises(ValueError):
            parse('pan iron 26 1 20 16 cells water lid\nadd rice 120')


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Transport(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        marinade=SRC.split('---')[4]
        extra=[marinade.replace('600 0 0','300 0 0\nfire 300 0 0'),
               marinade.replace('press 10','cut chicken up\npress 10'),
               SRC.split('---')[2].replace('16 cells','32 cells')]
        cls.rows=list(run(SRC+'---\n'+'\n---\n'.join(extra)))
        cls.ends=[r['parts'] for r in cls.rows if 'bite' in r]

    def test_marinade(self):
        p=self.ends[4][1]
        f=p['flow37']
        for key in ('salt_in','salt_out','sugar_in','sugar_out','glu_out'):
            self.assertGreater(f[key],0)
        for k in ('cells','flow37','umami_mg'):
            self.assertEqual(p[k],self.ends[10][1][k])
        self.assertGreater(self.ends[11][1]['cut']['drip_mg'],0)

    def test_ledger(self):
        for r in self.rows:
            self.assertLess(abs(r['pan']['residual_J']),.001)
            if r['trial'] in (1,2):
                self.assertEqual(r['vapor_mg'],0)
                self.assertAlmostEqual(sum(p['umami_mg']['glu'] for p in r['parts']),16.08,7)
        for p in self.ends[4]:
            self.assertGreaterEqual(p['umami_mg']['glu'],0)
        self.assertAlmostEqual(sum(p['umami_mg']['imp'] for p in self.ends[4]),201,7)

    def test_root(self):
        a,b=self.ends[2][1],self.ends[3][1]
        self.assertGreater(b['salt_mg'],a['salt_mg'])
        self.assertLess(abs(self.ends[12][1]['salt_mg']-a['salt_mg']),30)

    def test_gelatin(self):
        f=self.ends[5][1]['flow37']
        self.assertGreater(f['gelatin'],0)
        self.assertLess(f['gelatin'],.04*140000*.193)
        self.assertEqual(self.ends[4][1]['flow37']['gelatin'],0)

    def test_control(self):
        a,b=self.ends[6][1],self.ends[7][1]
        self.assertNotIn('flow37',b)
        self.assertGreater(a['salt_mg'],b['salt_mg'])
        self.assertGreater(a['flow37']['sugar_in'],0)

    def test_aroma(self):
        for parts in self.ends[8:10]:
            self.assertAlmostEqual(sum(p['pepper'] for p in parts),1)
        self.assertGreater(self.ends[9][0]['pepper'],self.ends[8][0]['pepper'])
