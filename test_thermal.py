import os
import unittest

import kitchen as k
import validate30


class Setup(unittest.TestCase):
    def test_guardrails(self):
        for text in ('grid slab auto 16', 'grid sphere 25 1', 'grid sphere 25 65',
                     'grid cylinder 25 16 nan', 'grid sphere auto 8\npan iron 180 1 20'):
            with self.assertRaises(ValueError):
                k.parse(text+'\nadd rice 180')
        with self.assertRaises(ValueError):
            k.parse('grid sphere 12 8\nadd potato 120\nheat 120 100 0')

    def test_merge_boundaries(self):
        text='pan iron 185 1 26\nadd rice 10.011\nadd rice 10.003\nadd rice 20 5\nfire 1 800 0\nadd rice 10'
        trial=k.compact_pan(k.parse(text)[0])
        self.assertEqual(len(trial),4)
        self.assertEqual(trial[0][2],20.014)
        self.assertEqual(trial[-1][2],10)


@unittest.skipUnless(os.getenv('JAVA_TEST'), 'requires Java 21')
class Heat(unittest.TestCase):
    def test_convergence(self):
        rows=list(validate30.evaluate())
        errors=[r['error_s'] for r in rows if r['case']=='spatial']
        self.assertTrue(all(a>b for a,b in zip(errors,errors[1:])))
        self.assertLess(abs(errors[-1]),.5)
        self.assertTrue(all(abs(r['drift_J'])<1e-4 for r in rows))
        self.assertTrue(all(30<r['t90_s']/60<37 for r in rows[:3]))

    def test_profiles(self):
        text=(k.engine.ROOT/'trials30.txt').read_text()
        text+='---\ngrid cylinder 30 12\nadd potato 80 25\nadd chicken 120 25\nenv 1000 25 200'
        rows=list(k.run(text))
        for x in rows:
            for p in x['parts']:
                v=p['thermal']
                self.assertEqual(len(v['temperatures']),v['layers'])
                self.assertAlmostEqual(p['core_C'],v['temperatures'][0])
        self.assertEqual(rows[-1]['state']['mass_mg'],200000)
        for p in rows[-1]['parts']:
            self.assertAlmostEqual(p['core_C'],25)
            self.assertAlmostEqual(p['shell_C'],25)
        warm,rest=[x['parts'][0] for x in rows if x['trial']==4][-2:]
        self.assertGreater(rest['core_C'],warm['core_C'])
        self.assertLess(rest['shell_C'],warm['shell_C'])
