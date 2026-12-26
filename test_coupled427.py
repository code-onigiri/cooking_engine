import unittest
from coupled427 import Contact,egg_response
from parcel415 import Parcel,mix,eat
from shape422 import state
from trial427 import prepare,PATH


class Coupled(unittest.TestCase):
    def test_exchange(self):
        p=Parcel()
        p.surround('a',mix([('water',9000),('salt',50)],'liquid'),1,1,temp=25)
        p.surround('b',mix([('flour',5000)],'dry'),1,1,temp=15)
        c=Contact(p,exposed=p.face)
        before=state(p)[0]
        c.advance(.25,ambient=15)
        self.assertAlmostEqual(before,state(p)[0])
        self.assertGreater(p.cells[p.face].stock['water']['liquid0@water'],0)

    def test_steam(self):
        p=Parcel()
        p.surround('a',mix([('water',9000),('salt',50)],'liquid'),1,1,temp=100)
        c=Contact(p,exposed=p.face)
        c.advance(2,100)
        self.assertGreater(c.steam.mass(),0)
        self.assertEqual(p.stock().amount('salt'),50)

    def test_setting(self):
        p=Parcel()
        p.surround('a',mix([('egg',9000)],'egg'),1,1,temp=87)
        c=Contact(p,exposed=p.face,setting=[p.face])
        c.advance(20)
        old=p.cells[p.face].den
        c.cool(2000)
        c.advance(10)
        self.assertGreater(old,.5)
        self.assertEqual(p.cells[p.face].den,old)
        self.assertLess(egg_response(65),egg_response(84))

    def test_chew(self):
        p=prepare()
        b=eat(p,mechanics=True,fracture_path=PATH)['meal']['bites'][0]
        h=b['samples']
        self.assertEqual(h[0]['broken427'],0)
        self.assertEqual(h[-1]['broken427'],len(PATH))
        for x,y in zip(h,h[1:]):
            self.assertIn(y['broken427']-x['broken427'],(0,1))
            self.assertLessEqual(x['released_mg'],y['released_mg'])
