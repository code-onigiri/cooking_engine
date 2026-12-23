import os
import unittest
from collections import Counter
from spatial412 import Spatial
from inventory411 import Stock
from kitchen import trace_batch
from dishes407 import pan


class Partition(unittest.TestCase):
    def test_hydrolysis(self):
        g=Spatial.__new__(Spatial)
        g.input=Stock()
        g.changes=[]
        s=Stock()
        s['water']['a']=18
        s['starch']['b']=324
        g.input.merge(s)
        g.convert(s,'x','water','sugar',18)
        g.convert(s,'x','starch','sugar',324)
        self.assertEqual(s['sugar'],Counter(a=18,b=324))
        self.assertEqual(s.mass(),342)
        with self.assertRaises(ValueError):g.convert(s,'x','water','sugar',1)

    def test_states(self):
        g=Spatial.__new__(Spatial)
        s=Stock()
        s['protein']['1@beef']=20000
        s['water']['1@beef']=80000
        g.raw=s
        g.cells={'x':s}
        g.rx={'x':[60,.5,0,0,.1,0,0]}
        state=g.partition('x')
        self.assertEqual(state.total(),20000)
        self.assertEqual(state['soluble_proxy'],125)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'JDK 21')
class Integration(unittest.TestCase):
    def test_geometry(self):
        plan=(pan+'layer 12 30 flour 70 water 80\nfire 180 240 0','flat',0,[])
        first=[]
        for side in ['surface','center','slice']:
            p=trace_batch([plan],side=side,enzyme=1)[0]
            g=p['graph']
            self.assertGreater(sum(v for _,_,_,j,v in g.changes if j=='sugar'),0)
            g.audit()
            first.append(p['meal']['bites'][0]['cells412'])
            self.assertEqual(g.raw.mass(),g.input.mass())
            self.assertEqual(g.initial_states,g.eaten_states)
        self.assertNotEqual(first[0],first[1])
        self.assertNotEqual(first[0],first[2])

    def test_mobile(self):
        from dishes409 import dumpling
        plan=(dumpling(),'pouch',0,[])
        total=[]
        first=[]
        for side in ['surface','center']:
            plate=trace_batch([plan],side=side)[0]
            bites=plate['meal']['bites']
            first.append(bites[0]['liquid_mg'])
            total.append(sum(b['liquid_mg'] for b in bites))
            for b in bites:
                self.assertLessEqual(b['liquid_mg'],b['food_mg']['water']+b['spill_mg']['water'])
        self.assertEqual(*total)
        self.assertNotEqual(*first)
