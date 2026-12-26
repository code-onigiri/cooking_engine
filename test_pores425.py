import os
import unittest
from trial425 import chicken, fry, Parcel, fracture


class Pores(unittest.TestCase):
    def test_limits(self):
        p=chicken()
        for option in [(181,0,60,.65,2.1e-9),(120,-1,60,.65,2.1e-9),(120,1,60,1.1,2.1e-9)]:
            with self.assertRaises(ValueError):
                fry([(p,175,180,30,.009,0,.05)],metrics=[],porous=[option])

    @unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java')
    def test_cooling(self):
        metrics=[]
        plans=[(chicken(),175,180,30,.009,0,dt) for dt in (.05,.25,.25)]
        runs=fry(plans,metrics=metrics,porous=[(120,120,60,x,2.1e-9) for x in (.65,.65,0)])
        for (p,out,*_),(_,phi,hot,cold,film,start,end) in zip(runs,metrics,strict=True):
            self.assertGreater(end,start)
            self.assertEqual(hot+cold+film,500000-out['oil'].mass())
            self.assertEqual(Parcel.load(p.save()).cells[p.face].porosity,phi)
            self.assertGreater(fracture(p.cells[p.face])['crisp'],0)
        self.assertEqual(sum(metrics[2][2:4]),0)
        self.assertGreater(metrics[0][3],0)
        self.assertAlmostEqual(metrics[0][6]-metrics[0][5],metrics[1][6]-metrics[1][5],delta=40)
