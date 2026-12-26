import unittest
from coupled427 import Contact
from parcel415 import Parcel,mix
from ledger428 import Structure


class LedgerTests(unittest.TestCase):
    def vessel(self):
        p=Parcel()
        p.surround('a',mix([('water',5000)],'cold'),4,1,temp=15)
        p.surround('b',mix([('water',8000),('salt',500)],'hot'),4,1,temp=100)
        return Contact(p,exposed=p.face)

    def test_condensation(self):
        s=self.vessel()
        s.advance(6,500)
        self.assertGreater(s.steam.mass(),0)
        amount=s.ledger.condense(s.p,s.steam,'a/0',10000)
        self.assertGreater(amount,0)
        self.assertLessEqual(s.p.cells['a/0'].temp,100)
        s.advance(10)
        self.assertLess(s.ledger.peak,1e-6)

    def test_fault(self):
        s=self.vessel()
        s.p.cells['a/0'].temp+=.01
        with self.assertRaises(ValueError):
            s.ledger.check(s.p,s.steam)

    def test_structure(self):
        p=Parcel()
        p.surround('base',mix([('flour',10000)],'dough'),4,1,gel=.5)
        c=p.cells[p.face]
        c.damage=.2
        v=Structure.read(c)
        self.assertEqual(v.gel_mg,3600)
        self.assertAlmostEqual(v.intact_protein_mg,664)
        self.assertEqual(v,Structure.read(Parcel.load(p.save()).cells[p.face]))

    def test_external_cooling_detected(self):
        s=self.vessel()
        s.p.cool(60)
        with self.assertRaises(ValueError):
            s.advance(0)

    def test_dry_transfer(self):
        p=Parcel()
        stock=mix([('starch',9000)],'d')
        stock['water']['d0@starch']=100
        p.surround('sheet',stock,1,1,temp=145)
        s=Contact(p,exposed=p.face,sorption=True)
        s.advance(1)
        self.assertEqual(s.steam.mass(),0)
