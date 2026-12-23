import os,unittest
from dishes415 import cook,wrap
from parcel415 import Parcel,Stock,mix,total,audit,fry,eat,digest
from validation415 import reference


class Snapshot(unittest.TestCase):
    def test_take(self):
        p=reference(180)
        old=p.stock()
        for amount in [1,177,12345]:
            q=p.take(amount)
            self.assertEqual(q.stock().mass(),amount)
            audit(old,total([q.stock(),p.stock()]))
            old=p.stock()
        with self.assertRaises(ValueError):p.take(50001)
        audit(old,p.stock())

    def test_corrupt(self):
        p=reference(180)
        q=Parcel.load(p.save())
        self.assertEqual(q.save(),p.save())
        q.edges[0][1]='missing'
        with self.assertRaises(ValueError):q.save()
        q=Parcel.load(p.save())
        q.cells[q.face].temp=float('nan')
        with self.assertRaises(ValueError):q.save()

    def test_press(self):
        p=reference(180)
        p.cavity='ring/0'
        p.press(1)
        self.assertEqual(p.opening,0)
        p.press(500)
        p.press(1)
        self.assertEqual(Parcel.load(p.save()).opening,1)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'JDK 21')
class Stages(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.pot,_=Parcel.cooked(cook())

    def sample(self):
        p=Parcel.load(self.pot.save())
        p.cool(1800)
        return wrap(p.take(38000))

    def test_roundtrip(self):
        p=self.sample()
        out=fry([(p,175,0,0,.014,0,.25)])[0][0]
        self.assertEqual(out.save(),p.save())

    def test_resume(self):
        p=self.sample()
        a,b=[x[0] for x in fry([(q,175,40,10,.014,0,.25) for q in (p,Parcel.load(p.save()))])]
        self.assertEqual(a.save(),b.save())
        self.assertEqual(len(a.cells),58)
        self.assertEqual(a.edges,p.edges)
        first=eat(a,limit=3)
        second=eat(Parcel.load(first['remainder'].save()),count=5)
        digest([first,second])
        self.assertEqual(first['remainder'].opening,1)
        self.assertEqual(second['remainder'].stock().mass(),0)

    def test_chain(self):
        p=self.sample()
        for c in p.cells.values():
            if c.region=='dough':c.enzyme=1
        a,loss,rx,_=fry([(p,190,330,120,.014,.6,.25)])[0]
        self.assertGreater(sum(c.reacted for c in a.cells.values()),0)
        self.assertGreater(loss['leak'].mass(),0)
        self.assertGreater(sum(x[0] for x in rx.values()),0)
        self.assertEqual(a.opening,.6)
        self.assertEqual(a.stock().mass()+sum(x.mass() for x in loss.values()),606000)
