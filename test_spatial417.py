import unittest
from spatial417 import build,cavity,mix


class Spatial(unittest.TestCase):
    def test_shift(self):
        core=mix([('water',14000)],'c')
        skin=mix([('flour',9000)],'s')
        for shift in (0,.2):
            p,w=build(core,[(skin,4)],shift,.01)
            q,v=build(core,[(skin,4)],-shift,.01)
            self.assertEqual(w,v[::-1])
            self.assertEqual(p.stock().mass(),23000)
            self.assertEqual(len(w),4 if shift else 2)
            self.assertEqual(p.stock(),q.stock())
            p.cells[p.cavity].temp=100
            cavity(p,1,2,0)
            self.assertGreater(p.opening,0)
            self.assertEqual(p.stock(),q.stock())
