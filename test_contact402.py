import os
import unittest

from kitchen import parse
from suite40 import batch, menu


class Controls(unittest.TestCase):
    def test_invalid(self):
        for x in ('-1 .3 20','2.7 1.1 40','2.7 .3 nan'):
            with self.assertRaises(ValueError):
                parse('pan iron 185 1.2 26 16 cells meal\nadd rice 180\ntoss '+x)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Contact(unittest.TestCase):
    def test_motion(self):
        src=next(menu())[2]
        moved=src.replace('fire 100','toss 2.7 0.3 60\nfire 100')
        split=moved.replace('fire 100','fire 50 3750 0.9\nfire 50')
        rows=[g[-1] for g in batch([('', '', s) for s in
              [src,moved,split,moved.replace('2.7','0')]])]
        a,b,c,d=rows
        for r in rows:
            x=r['contact402']
            self.assertLessEqual(x['contact_m2s'],x['baseline_m2s'])
            self.assertAlmostEqual(x['contact_m2s']+2*x['lifted_m2s'],x['exposed_m2s'])
            self.assertLess(abs(r['pan']['residual_J']),.001)
        self.assertLess(b['contact402']['contact_m2s'],a['contact402']['contact_m2s'])
        self.assertGreater(b['contact402']['exposed_m2s'],a['contact402']['exposed_m2s'])
        self.assertNotEqual(a['vapor_mg'],b['vapor_mg'])
        for x,y in [(a,d),(b,c)]:
            for field in ('meal','bite','contact402','title'):
                self.assertEqual(x[field],y[field])
