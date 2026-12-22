import os
import unittest
from cycle406 import scenarios,pan
from kitchen import parse,compact_pan,compile_trials
from split40 import split
from suite40 import batch


class Budget(unittest.TestCase):
    def test_capacity(self):
        src=pan+'\n'.join('add rice 180 '+str(t) for t in range(32))
        ops=list(compile_trials([compact_pan(parse(src)[0])]))
        self.assertFalse(any(op.startswith('scatter406') for op in ops))
        self.assertEqual(sum(op.startswith('add ') for op in ops),32)
        with self.assertRaises(ValueError):
            parse(pan+'add rice 180\nplace rim')


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Auto(unittest.TestCase):
    def test_cycles(self):
        tests=dict(scenarios())
        tests['split']='\n'.join(split(tests['remix']))
        tests['odd']=pan+'add rice 180.007'
        tests['oddref']=tests['odd'].replace(' auto',' spatial')
        data={k:r[-1] for k,r in zip(tests,batch([(k,'',s) for k,s in tests.items()]),strict=True)}
        for r in data.values():
            self.assertLess(abs(r['pan']['residual_J']),.001)
        self.assertEqual(data['odd']['input_mg'],data['oddref']['input_mg'])
        for a,b in [('single','three'),('remix','split')]:
            for k in ('meal','bite','cycle','vapor_mg','title'):
                self.assertEqual(data[a][k],data[b][k])
        self.assertEqual(data['still']['cycle']['joined'],0)
        self.assertEqual(data['remix']['cycle']['joined'],1)
        self.assertGreater(data['remix']['cycle']['bridge_mg'],0)
        self.assertEqual(data['late']['cycle']['families'],2)
        self.assertNotEqual(data['single']['vapor_mg'],data['late']['vapor_mg'])
        cold=data['steam5']['cycle']
        self.assertGreater(cold['condensed_mg'],data['steam80']['cycle']['condensed_mg'])
        self.assertGreater(cold['returned_J'],2.26*cold['condensed_mg'])
        self.assertGreater(data['grain']['parts'][-1]['water36']['incoming'],0)
        self.assertGreater(data['meat']['parts'][-1]['water36']['outgoing'],0)
