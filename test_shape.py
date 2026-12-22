import os
import unittest
import kitchen as k


@unittest.skipUnless(os.getenv('JAVA_TEST'), 'requires Java 21')
class Geometry(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        src=(k.engine.ROOT/'trials34.txt').read_text().split('---')[-1]
        cls.rows=list(k.run('\n---\n'.join([src,src.replace('fire 30 900','fire 10 900 0.1\nfire 20 900'),
            src.replace(' shrink',''),src.replace('16 cells','64 cells'),
            src.replace('chicken','beef'),src.replace('chicken','pork')])))
        cls.ends=[r['parts'][1] for r in cls.rows if 'bite' in r]

    def test_inventory(self):
        for r in self.rows:
            self.assertLess(abs(r['pan']['residual_J']),1e-4)
            self.assertEqual(sum(p['mass_mg'] for p in r['parts'])+r['vapor_mg'],sum(r['input_mg'].values()))
            self.assertEqual(sum(p['salt_mg'] for p in r['parts']),r['input_mg']['salt'])
            for p in r['parts']:
                if 'shape' in p:
                    g=p['shape']
                    self.assertAlmostEqual(g['scale']**3*g['initial_mg'],p['mass_mg'])
                    self.assertAlmostEqual(g['footprint_mm2']*p['mm'],p['mass_mg'])
                    self.assertEqual(p['mm'],p['thermal']['diameter_mm'])

    def test_cut(self):
        for i,r in enumerate(self.rows):
            if r['action'][0]=='cut' and 'shape' in r['parts'][1]:
                p,q=self.rows[i-1]['parts'][1],r['parts'][1]
                self.assertEqual(p['cells'],q['cells'])
                self.assertEqual(p['mm'],2*q['mm'])
                self.assertEqual(2*p['shape']['footprint_mm2'],q['shape']['footprint_mm2'])

    def test_feedback(self):
        a,b,fixed,fine,beef,pork=self.ends
        for name in ('cells','cut','shape'):
            self.assertEqual(a[name],b[name])
        self.assertNotIn('shape',fixed)
        self.assertNotEqual(a['cells'],fixed['cells'])
        for p in (a,beef,pork):
            self.assertLess(p['shape']['mm'],7)
        self.assertLess(abs(a['core_C']-fine['core_C']),1.5)
        self.assertLess(abs(a['cut']['drip_mg']-fine['cut']['drip_mg']),150)
