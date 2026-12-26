import unittest,os
from trial424 import base,sauce,honey
from soak424 import soak,Liquid,FLAKE,PLAIN,FROST
from parcel415 import Parcel,fry


class Soak(unittest.TestCase):
    def test_reference(self):
        for mat in (FLAKE,PLAIN,FROST):
            for t in (0,30,60,90,180,300):
                self.assertAlmostEqual(mat.change(mat.uptake(t)),t/(mat.half_loss+t))
        self.assertAlmostEqual(honey(20).mu,14.095)
        self.assertAlmostEqual(honey(40).mu,1.3467)

    def test_finite(self):
        p=base('jp01174')
        s=sauce([('water',5000)],65)
        for wetting in (0,1):
            q,r,d,m=soak(p,s,FLAKE,Liquid(.001,wetting=wetting),300,0)
            self.assertEqual(q.stock().mass(),25000)
            self.assertEqual(m['inside_mg'],wetting*5000)
            self.assertEqual(q.save(),Parcel.load(q.save()).save())
            self.assertLess(m['heat_error_J'],1e-7)
        self.assertEqual(s.stock.mass(),5000)
        self.assertEqual(p.stock().mass(),20000)

    def test_after_lift(self):
        from soak424 import rest_on_plate
        fluid=Liquid(.1)
        q,*_=soak(base("jp01079"),sauce([("jp17019",60000)]),FLAKE,fluid,1,1)
        r=rest_on_plate(q,FLAKE,fluid,30)
        later=rest_on_plate(Parcel.load(r.save()),FLAKE,fluid,270)
        self.assertLess(r.cells[r.face].stock.mass(),q.cells[q.face].stock.mass())
        self.assertEqual(later.face,"matrix/3")
        self.assertEqual(q.stock().mass(),later.stock().mass())
        self.assertGreater(later.cells[later.face].wet,q.cells["matrix/3"].wet)

    def test_drip(self):
        for fluid in (Liquid(.001),Liquid(2,14)):
            self.assertGreater(fluid.retained(8000,.004,.06,1),fluid.retained(8000,.004,.06,30))
        self.assertEqual(Liquid(.001,100).retained(8000,.004,.06,30),8000)

    @unittest.skipUnless(os.getenv('JAVA_TEST'),'Java')
    def test_heat(self):
        p,*_=soak(base('jp01174'),sauce([('milk',50000)]),FLAKE,Liquid(.002),30)
        q=fry([(p,160,20,0,.008,0,.1)],devices=[('pan',False)])[0][0]
        self.assertGreater(q.cells['matrix/3'].wet,0)
