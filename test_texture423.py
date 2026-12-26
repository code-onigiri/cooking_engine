import os,unittest
from texture423 import load,response,pour
from reuse422 import ingredient
from parcel415 import Parcel,eat,digest,audit,total
from layers423 import frozen


class Texture(unittest.TestCase):
    def test_damage(self):
        p=frozen(4)
        q=load(p,'bite',30)
        self.assertEqual(p.stock(),q.stock())
        self.assertLess(response(q.cells['ice/0']).force,response(p.cells['ice/0']).force)
        self.assertEqual(q.save(),Parcel.load(q.save()).save())

    def test_yield(self):
        p=ingredient('sauce',[('jp17036',50000)])
        self.assertIsNone(pour(p,14,1,2,20)[1])
        a,b=pour(p,30,1,2,20)
        audit(p.stock(),total([a.stock(),b.stock()]))
        self.assertEqual(b.stock().mass(),2535)

    def test_hysteresis(self):
        p=ingredient('j',[('jp11198',2001),('water',27999)],25)
        c=p.cells[p.face]
        self.assertLess(response(c,True).solid,response(c).solid)

    @unittest.skipUnless(os.getenv('JAVA_TEST'),'Java')
    def test_oral(self):
        p=frozen(4)
        plates=[eat(q,mechanics=True) for q in (p,load(p,'bite',30))]
        digest(plates)
        a,b=[x['meal']['bites'][3] for x in plates]
        self.assertGreater(a['threshold_N'],b['threshold_N'])
