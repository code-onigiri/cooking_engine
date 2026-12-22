import copy
import os
import unittest
import kitchen as k
import sensitivity32


@unittest.skipUnless(os.getenv('JAVA_TEST'), 'requires Java 21')
class LayerTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rows=list(k.run((k.engine.ROOT/'trials32.txt').read_text()))
        cls.final=[r for r in cls.rows if 'bite' in r]

    def test_segmentation(self):
        a,_,b,*_=self.final
        self.assertEqual(a['parts'][1]['cells'],b['parts'][1]['cells'])
        self.assertEqual(a['vapor_mg'],b['vapor_mg'])
        self.assertEqual(a['bite'],b['bite'])

    def test_transport(self):
        early,late,_,rice,potato=self.final
        self.assertGreater(early['parts'][1]['core_mg']['salt'],late['parts'][1]['core_mg']['salt'])
        for r in (early,late):
            self.assertEqual(sum(p['salt_mg'] for p in r['parts']),6000)
        meat=rice['parts'][2]['cells']
        self.assertLess(meat[0]['den'],meat[-1]['den'])
        tuber=potato['parts'][1]['cells']
        self.assertLess(tuber[0]['gel'],tuber[-1]['gel'])
        self.assertTrue(all(p['mg']['water']>0 for p in tuber))

    def test_tamper(self):
        for field in ('C','den','mg'):
            r=copy.deepcopy(self.final[0])
            cell=r['parts'][1]['cells'][3]
            if field=='mg':
                cell[field]['salt']+=1
            else:
                cell[field]=0.
            with self.assertRaises(RuntimeError):
                k.audit_phase(r)

    def test_resolution(self):
        rows=list(sensitivity32.evaluate())
        self.assertLessEqual(abs(rows[-1]['salt_mg']-rows[2]['salt_mg']),5)
        self.assertLess(abs(rows[-1]['core_C']-rows[2]['core_C']),.1)
