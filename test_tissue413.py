import os
import unittest
from kitchen import run
from validate35 import slab


@unittest.skipUnless(os.getenv("JAVA_TEST"),"requires java")
class Tissue(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        tests=[slab(k,70,1,25,layers=16) for k in ('chicken','beef','jp11127','fish')]
        tests.extend([slab('onion',t,1,6,layers=16) for t in (55,75)])
        tests.append(tests[1]+'\nenv 900 4 95')
        tests.append(slab('beef',70,1,25,layers=16,step=1))
        cls.rows=[r['parts'][-1] for r in run('\n---\n'.join(tests),tissue413=True) if 'bite' in r]

    def test_profiles(self):
        self.assertEqual([r['tissue413']['profile'] for r in self.rows[:3]],['breast','brisket','loin'])
        self.assertNotIn('tissue413',self.rows[3])

    def test_membrane(self):
        self.assertEqual(self.rows[4]['tissue413']['loss_pct'],0)
        self.assertGreater(self.rows[5]['tissue413']['loss_pct'],0)

    def test_cooling(self):
        self.assertGreaterEqual(self.rows[6]['tissue413']['loss_pct'],self.rows[1]['tissue413']['loss_pct'])

    def test_step(self):
        self.assertAlmostEqual(self.rows[7]['tissue413']['loss_pct'],self.rows[1]['tissue413']['loss_pct'],delta=.1)

    def test_fit(self):
        from validation413 import evaluate
        rows=evaluate(write=False)
        self.assertEqual(sum(r['role']=='external' for r in rows),12)
        for r in rows:
            self.assertTrue(0<=r['projected']<=100)
            if r['role']=='fit':self.assertAlmostEqual(r['error_pp'],0,places=3)
