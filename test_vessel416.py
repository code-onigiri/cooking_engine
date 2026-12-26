import unittest,os
from dough416 import proof,grid,allocate,serve,reload_meal
from parcel415 import Parcel,fry,mix


class TestVessel(unittest.TestCase):
    def test_gas(self):
        for h in (0,8,16,30,48):
            raw,s,g,m=proof(h)
            self.assertEqual(raw.mass(),s.mass()+g.mass())
            self.assertEqual(m['sugar_mg'],g.mass()+m['ethanol_eq_mg'])
        self.assertEqual(proof(24,0)[3]['volume'],1)
        self.assertLess(proof(8)[3]['volume'],proof(30)[3]['volume'])

    def test_notch(self):
        self.assertEqual(grid(False,0,.12,.52)[1],0)
        self.assertGreater(grid(False,-.2,.12,.52)[1],0)
        self.assertGreater(grid(False,0,.45,.52)[1],0)
        for role in grid(False)[0]:self.assertEqual(role,role[::-1])

    @unittest.skipUnless(os.getenv('JAVA_TEST'),'Java')
    def test_restart(self):
        p=Parcel()
        p.surround('dough',mix([('water',5000),('flour',6300)],'t'),3,3)
        plans=[(p,175,15,2,.004,0,.25)]
        snaps=[]
        a=fry(plans,stop=21,snapshots=snaps)[0]
        b=fry(plans,resume=snaps)[0]
        self.assertEqual(a[0].save(),b[0].save())
        self.assertEqual(a[1:3],b[1:3])
        with self.assertRaises(ValueError):fry(plans,resume=snaps,devices=[('oven',False)])
        cut=allocate([(p,grid(False)[0])])[0]
        first,data=serve(p,cut,4)
        q,remaining=reload_meal(data)
        self.assertEqual(q.save(),first['remainder'].save())
        self.assertEqual(q.stock().mass(),sum(sum(v) for v in remaining.values()))
