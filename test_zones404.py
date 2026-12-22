import os
import unittest
from kitchen import parse
from suite40 import batch,menu
from split40 import split

class Parse(unittest.TestCase):
    def test_invalid(self):
        for cmd in ('zones 3 .6 .7','zones -1 0 1','zones 3 nan 0','source net 0 011\nzones 3 .1 .6'):
            with self.assertRaises(ValueError):
                parse('pan iron 185 1.2 26 16 cells meal\n'+cmd+'\nadd rice 20')


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Zone(unittest.TestCase):
    def test_split(self):
        n,c,s=next(menu())
        s=s.replace('add oil','zones 3 .07 .78\nadd oil')
        a,b=[r[-1] for r in batch([(n,c,s),(n,c,'\n'.join(split(s)))])]
        for k in ('meal','bite','zones','title'):
            self.assertEqual(a[k],b[k])
        self.assertGreater(a['zones']['mid_C'],a['zones']['rim_C'])
        self.assertGreater(a['zones']['trapped_mg'],0)
        self.assertLess(abs(a['pan']['residual_J']),.001)

    def test_uniform(self):
        s='pan iron 20 1.2 26 16 cells meal\nzones 3 .1111111111111111 .3333333333333333\nadd water 300\nfire 20 1200 1'
        z=next(batch([('','',s)]))[-1]['zones']
        self.assertAlmostEqual(z['centre_C'],z['rim_C'])
        self.assertEqual(z['trapped_mg'],0)
