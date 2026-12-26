import unittest
from parcel415 import Parcel,mix
from coupled427 import Contact
from calibrate429 import fit,uptake
from transport429 import LOW,HIGH,TAU,UPTAKE,partition,oil_endpoint


def session(food='chicken'):
    p=Parcel()
    p.surround('f',mix([(food,100000)],'material'),15,1,temp=20)
    return Contact(p,exposed=p.face,retention=True)


class Transport(unittest.TestCase):
    def test_fit(self):
        minutes,a,b=fit()
        self.assertEqual((60*minutes,a,b),(TAU,LOW,HIGH))
        self.assertAlmostEqual(UPTAKE,uptake())

    def test_split(self):
        a=session()
        a.sealed_hold(70,7200)
        b=session()
        for _ in range(120):b.sealed_hold(70,60)
        self.assertLessEqual(abs(a.drip.mass()-b.drip.mass()),1)
        self.assertEqual(b.drip.mass()+b.p.stock().mass(),100000)
        self.assertLess(b.ledger.peak,1e-6)
        b.advance(3)
        c=Parcel.load(b.p.save()).cells[b.p.face]
        self.assertEqual(c.expressed,b.p.cells[b.p.face].expressed)
        self.assertAlmostEqual(sum(vars(partition(c)).values()),c.stock.amount('water'))

    def test_no_protein(self):
        a=session('water')
        a.sealed_hold(70,7200)
        self.assertEqual(a.drip.mass(),0)

    def test_oil(self):
        self.assertAlmostEqual(oil_endpoint(.836,.503)[0],14.5)
        self.assertLess(oil_endpoint(.836,.503,drain_s=600)[2],oil_endpoint(.836,.503,drain_s=5)[2])

    def test_exclusion(self):
        from trial429 import meat
        from transport429 import Curve
        for name,expected in [('chicken',62950),('duck',61505),('pork',61600)]:
            rows=meat(Curve(2700,67,12,.9),only=name)
            self.assertTrue(rows)
            for r in rows:
                self.assertEqual(r['mobile_mg'],expected)
                self.assertEqual(r['role'],'test')
