import unittest
import cooking_engine as c

class Tests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.d={k:list(c.release(rows)) for k,_,rows in c.series((c.ROOT/'demo.csv').read_text())}
    def test_bounds(self):
        self.assertIsNone(c.intensity('sweet',410))
        for k,curve in c.CURVES.items():
            for x,y in curve:
                self.assertAlmostEqual(c.intensity(k,x),y)
        self.assertAlmostEqual(c.oav(5.2,2.6),2)
    def test_swallow(self):
        self.assertEqual(len(self.d),14)
        for d in self.d.values():
            self.assertIn(d[-41]['stage'],('auto','limit'))
            self.assertTrue(all(x['stage']=='after' for x in d[-40:]))
            self.assertAlmostEqual(d[-29]['signal'],d[-41]['signal']*.04)
            self.assertAlmostEqual(d[-1]['sec']-d[-41]['sec'],20)
    def test_mechanics(self):
        a=self.d['fresh']
        self.assertGreater(a[0]['crisp'],a[2]['crisp'])
        self.assertLess(a[2]['juice_g'],a[10]['juice_g'])
        self.assertGreater(a[0]['crisp'],self.d['rested'][0]['crisp'])
        self.assertLess(a[10]['py_proxy'],self.d['dark'][10]['py_proxy'])
        self.assertAlmostEqual(self.d['rice0'][-41]['sec'],25.25)
    def test_panel(self):
        self.assertIsNotNone(c.panel_estimate('carrot',Sweetness=3.4,Bitter=2.3,Crisp=3.4))
        self.assertIsNone(c.panel_estimate('mozzarella'))
        self.assertIsNone(c.panel_estimate('carrot',Sweetness=34,Bitter=2.3,Crisp=3.4))
    def test_bridge(self):
        import os
        if os.environ.get('JAVA_TEST'):
            self.assertEqual(c.physics(c.ROOT/'demo.mouth'),(c.ROOT/'demo.csv').read_text())
        else:
            self.skipTest('JAVA_TEST=1 to run Java integration')
