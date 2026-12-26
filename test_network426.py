import unittest
from trial426 import cutlet,sauce
from network426 import contact


class Network(unittest.TestCase):
    def setUp(self):
        self.p=cutlet()
        self.path=['coat/'+str(i) for i in reversed(range(6))]
        self.b=sauce([('water',8000),('salt',250)],65)

    def run_case(self,t,**options):
        return contact(self.p,self.p,self.b,self.path,t,**options)

    def test_path(self):
        with self.assertRaises(ValueError):
            contact(self.p,self.p,self.b,self.path[::2],1)
        with self.assertRaises(ValueError):
            self.run_case(1,film_mg=30000)

    def test_budget(self):
        for liquid in ('water','oil'):
            self.p.cells[self.p.face].porosity=.7
            self.b=sauce([(liquid,60)])
            q,s,rows=self.run_case(10000)
            self.assertEqual(s.stock.mass(),0)
            self.assertEqual(q.stock().mass()+s.stock.mass(),self.p.stock().mass()+60)
            for r in rows:
                self.assertAlmostEqual(r['void_mm3'],sum(r[k] for k in ('air_mm3','initial_liquid_mm3','added_mm3')))
            self.assertEqual(self.b.stock.mass(),60)

    def test_transport(self):
        for c in self.p.cells.values():
            c.porosity=.7
        def uptake(t,**opts):
            return sum(x['added_mg'] for x in self.run_case(t,**opts)[2])
        self.assertGreater(uptake(1),0)
        self.assertEqual(uptake(1),uptake(8,mu=.008))
        self.assertEqual(uptake(100,connected=0),0)
        self.assertEqual(uptake(0),0)
        self.assertLess(uptake(.001),uptake(1))
