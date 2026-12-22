import copy
import os
import unittest
import kitchen as k
import audit31


class Syntax(unittest.TestCase):
    def test_layer_guard(self):
        for bad in ('1','65','nan','8 2'):
            with self.assertRaises(ValueError):
                k.parse(f'pan iron 180 1 24 {bad}\nadd egg 20')

    def test_batches(self):
        t=k.parse('pan iron 185 1 24 16\nadd salt .01\nadd salt .03\nfire 1 0 0\nadd salt .01')[0]
        self.assertEqual(k.compact_pan(t)[0][2],.04)
        self.assertEqual(len(k.compact_pan(t)),3)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Ledger(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rows=list(k.run((k.engine.ROOT/'trials31.txt').read_text()))
        cls.final=[x for x in cls.rows if 'bite' in x]

    def test_segmentation(self):
        ref,split,portions,late,legacy=self.final
        for other in (split,portions):
            # 'op' is the Java command index, which changes when a step is split.
            def physical(row):
                return {k:v for k,v in row['state'].items() if k!='op'}
            self.assertEqual(physical(ref),physical(other))
            for key in ('title','candidates','bite','input_mg','vapor_mg'):
                self.assertEqual(ref[key],other[key],key)
            for p,q in zip(ref['parts'],other['parts'],strict=True):
                for key in ('core_mg','shell_mg','shell_C','core_C'):
                    self.assertEqual(p[key],q[key])
                if p['mm']:
                    self.assertEqual(p['thermal']['temperatures'],q['thermal']['temperatures'])
        self.assertNotEqual(ref['parts'][1]['coat'],late['parts'][1]['coat'])
        self.assertNotIn('thermal',legacy['parts'][1])

    def test_disruption_detected(self):
        for key in ('temp','mass','energy'):
            x=copy.deepcopy(self.final[0])
            if key=='temp':
                x['parts'][1]['thermal']['temperatures'][2]+=1.
            elif key=='mass':
                x['parts'][1]['shell_mg']['water']+=1
            else:
                x['pan']['vapor_J']+=1
            with self.assertRaises(RuntimeError):
                k.audit_phase(x)

    def test_fuzz(self):
        rows=list(audit31.audit())
        self.assertEqual(len(rows),216)
        for r in rows:
            self.assertEqual(r['mass_error_mg'],0)
            self.assertLess(abs(r['heat_error_J']),1e-3)
            self.assertLess(abs(r['projection_error_J']),1e-3)
