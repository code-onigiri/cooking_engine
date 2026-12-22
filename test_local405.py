import os
import unittest
from kitchen import parse
from local405 import recipe
from suite40 import batch
from split40 import split

class Placement(unittest.TestCase):
    def test_parse(self):
        for s in ('add oil 12\nplace mid','add rice 20\nplace left','add rice 20\nplace mid\nplace rim'):
            with self.assertRaises(ValueError):
                parse('pan iron 185 1.2 26 16 cells meal\nzones 3 .07 .78 spatial\n'+s)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Local(unittest.TestCase):
    def test_exchange(self):
        a=recipe()
        data=[a,recipe(stir=.6),recipe(places=('rim','mid','centre')),
              '\n'.join(split(a)),recipe(places=('mid',)*3)]
        runs=[g[-1] for g in batch([('','',s) for s in data])]
        still,mix,rev,cut,pile=[[p for p in r['parts'] if p['token']!='main'] for r in runs]
        for r in runs:
            self.assertEqual(r['vapor_mg']+r['state']['mass_mg'],192000)
            self.assertLess(abs(r['pan']['residual_J']),.001)
        self.assertEqual(runs[0]['meal'],runs[3]['meal'])
        self.assertEqual([p['local'] for p in still],[p['local'] for p in cut])
        for group in (still,mix,rev,cut,pile):
            self.assertEqual(len(group),3)
            for p in group:
                self.assertAlmostEqual(sum(p['local'][k] for k in ('centre','mid','rim')),1)
        for group in (still,rev):
            self.assertEqual(min(group,key=lambda p:p['water_mg'])['local']['mid'],1)
            self.assertGreater(group[1]['charred'],group[0]['charred'])
        for p,q in zip(still,reversed(rev)):
            self.assertLess(abs(p['water_mg']-q['water_mg']),100)
        self.assertLess(max(p['water_mg'] for p in mix)-min(p['water_mg'] for p in mix),500)
        self.assertLessEqual(sum(p['local']['area_m2s'] for p in pile),3.141593*.13**2/3*100)
