import os
import unittest
from collections import Counter
from dishes409 import dumpling
from kitchen import serve_batch
from service410 import melt,split


class Model(unittest.TestCase):
    def test_curve(self):
        self.assertEqual((melt(28),melt(37)),(0,1))
        self.assertAlmostEqual(melt(31.9),3.9/9)

    def test_integer_split(self):
        q=Counter(a=5,b=7)
        self.assertEqual(sum(split(q,7).values()),7)
        self.assertEqual(sum(q.values()),5)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java')
class Service(unittest.TestCase):
    def test_sequence(self):
        s=dumpling()
        cold=(1800,5,.85)
        plans=[(s,'pouch',0,seq) for seq in ([],[cold],[cold,(600,100,1)],[(900,5,.85)]*2)]
        plans.append((s,'roll',.35,[cold]))
        fresh,chilled,hot,twice,roll=serve_batch(plans)
        self.assertEqual(chilled['history'][-1],twice['history'][-1])
        self.assertLess(chilled['history'][-1]['p2']['melt'],fresh['history'][-1]['p2']['melt'])
        self.assertGreater(hot['history'][-1]['p2']['melt'],chilled['history'][-1]['p2']['melt'])
        self.assertGreater(roll['history'][-1]['p4']['high'],roll['history'][-1]['p4']['low'])
        for plate in [fresh,chilled,hot,twice,roll]:
            self.assertLess(abs(plate['energy_error_J']),.001)
            def ledger(state):
                return sum((Counter(n['water'])+Counter(n['vapor']) for n in state.values()),Counter())
            self.assertEqual(ledger(plate['history'][0]),ledger(plate['history'][-1]))
            for b in plate['meal']['bites']:
                self.assertAlmostEqual(b['java']['C'],b['samples'][-1]['C'])
                self.assertEqual(b['java']['saliva_mg'],b['samples'][-1]['saliva_mg'])
