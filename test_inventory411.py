import os
import unittest
from collections import Counter
from dishes407 import pan
from dishes409 import dumpling
from inventory411 import Graph,Stock,apportion,eugenol_pa,MASS
from kitchen import run,trace_batch


class Units(unittest.TestCase):
    def test_microflux(self):
        q=Counter(a=500,b=300,c=200)
        carry=Counter()
        for i in range(500):apportion(q,1,carry)
        self.assertEqual(q,Counter(a=250,b=150,c=100))

    def test_no_overdraw(self):
        s=Stock()
        s['water']['cup']=11
        with self.assertRaises(ValueError):s.send(Stock(),dict(water=12))
        self.assertEqual(s.mass(),11)

    def test_eugenol(self):
        self.assertAlmostEqual(eugenol_pa(25),3.01)
        self.assertAlmostEqual(eugenol_pa(78.45-1e-8),eugenol_pa(78.45),places=5)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java')
class Trace(unittest.TestCase):
    def test_transport(self):
        rice=pan+'add oil 10\nadd rice 210\nadd salt 1\nadd salt 1\nfire 80 600 .3'
        wrap=dumpling().replace('mince 70','mince 45 pork 25 jp17062 1').replace('steam 3','steam 35')
        plans=[(rice,'flat',0,[]),(wrap,'pouch',.1,[(30,20,.4)]),
               (wrap,'pouch',.1,[(15,20,.4)]*2)]
        a,b,c=trace_batch(plans)
        self.assertEqual(b['history'][-1],c['history'][-1])
        g=a['graph']
        self.assertEqual(len(g.input['salt']),2)
        self.assertEqual(g.input.amount('salt'),2000)
        self.assertTrue(0<g.nodes['main'].amount('salt')<2000)
        for i in range(3):
            self.assertGreater(sum(s.amount('salt') for key,s in a['cooked'].items() if key.startswith(f'p1_{i}/')),0)
        for plate in (a,b,c):
            plate['graph'].audit()
            for bite in plate['meal']['bites']:
                for k in MASS:
                    self.assertEqual(sum(row[k] for row in bite['bolus_origins'].values()),bite['bolus_mg'][k])
        g=b['graph']
        self.assertTrue(g.subsets)
        self.assertGreater(g.nodes['spill'].mass(),0)
        self.assertGreater(g.nodes['exhaust'].amount('clove'),0)
        self.assertGreater(g.nodes['bite/1'].amount('imp'),0)
        self.assertGreater(g.nodes['bite/1'].amount('clove'),0)
        g.nodes['bite/1']['water']['invalid']=1
        with self.assertRaises(ValueError):g.audit()

    def test_tracing_passive(self):
        script=dumpling(seconds=160)
        a=list(run(script))[-1]
        b=list(run(script,trace411=True))[-1]
        for k in ('parts','meal','pan','surfaces','links','oral409'):
            self.assertEqual(a[k],b[k])
        Graph(b).audit()

    def test_unstacked_cut(self):
        script=pan+'add water 30\nadd chicken 140\nfire 50 950 0\ncut chicken\nfire 60 700 0'
        for step in run(script,trace411=True):
            Graph(step).audit()

    def test_broth(self):
        s=pan+'add water 100\nadd salt .8\nadd sugar 1.2\nfire 50 600 0'
        p=trace_batch([(s,'broth',0,[(5,20,.4)])])[0]
        self.assertEqual(p['graph'].nodes['main'].mass(),0)
        self.assertTrue(all(b['event']=='sip' for b in p['meal']['bites']))
        self.assertEqual(sum(b['food_mg']['salt'] for b in p['meal']['bites']),800)

    def test_origin_cut_and_steam(self):
        x=dumpling()
        p=trace_batch([(x,'pouch',0,[])])[0]
        g=p['graph']
        self.assertTrue(any(s['water']['1@water'] for key,s in p['cooked'].items() if key.startswith('p')))
        self.assertEqual(sum(s['water']['1@water'] for s in g.nodes.values()),240000)
