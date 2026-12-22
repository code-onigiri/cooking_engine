import math
import os
import unittest
import kitchen as k


class PanTests(unittest.TestCase):
    def test_validation(self):
        for line in ('fire 5 1000 .5', 'pan iron 200 1 24\nadd rice 100\nheat 5 100 .5',
                     'pan gas 80 1 24\nadd egg 60', 'pan iron 200 0 24\nadd egg 60',
                     'pan iron 200 1 24\nadd egg 60\nfire 60 inf 0'):
            with self.assertRaises(ValueError):
                k.parse(line)

    @unittest.skipUnless(os.getenv('JAVA_TEST'), 'requires Java 21')
    def test_budget_and_controls(self):
        source = (k.engine.ROOT/'trials29.txt').read_text()
        control = 'pan iron 80 1 24\nadd water 250\nfire 15 0 .2'
        spice = 'pan iron 140 1 24\nadd oil 80 140\nadd jp17062 1 140\nfire 10 800 .3'
        split = 'pan iron 185 1.2 26\nadd rice 180\nfire 1 1500 .5'
        rows = list(k.run('---\n'.join([source, control+'\n', spice+'\n', split+'\n',
                    split.replace('rice 180','rice 90\nadd rice 90')+'\n', 'add egg 50'])))
        a, b, c, d, off, cloves, single, double, old = [x for x in rows if 'bite' in x]
        self.assertNotIn('pan', old)
        self.assertGreater(off['vapor_mg'], 0)
        self.assertLess(off['state']['temp'], 80)
        self.assertGreater(cloves['state']['temp'], 100)
        self.assertLess(cloves['state']['clove'], math.exp(-.0015*10))
        self.assertAlmostEqual(single['pan']['temp_C'], double['pan']['temp_C'], delta=.05)
        self.assertGreater(b['pan']['capacity_J_K'], a['pan']['capacity_J_K'])
        self.assertGreater(c['vapor_mg'], a['vapor_mg'])
        self.assertGreater(d['parts'][1]['clumps'], a['parts'][1]['clumps'])
        self.assertGreater(c['parts'][1]['charred'], 0)
        for row in (a,b,c,d):
            p = row['pan']
            self.assertEqual(row['state']['mass_mg']+row['vapor_mg'], 312500)
            self.assertAlmostEqual(p['input_J'], row['action'][2]*75, places=4)
            self.assertAlmostEqual(p['input_J']-p['loss_J']-p['food_J'],
                                   (p['temp_C']-185)*p['capacity_J_K'], places=4)
            self.assertEqual(p['trace'][-1][2], row['vapor_mg'])
            self.assertLess(min(t[1] for t in p['trace']), 185)
