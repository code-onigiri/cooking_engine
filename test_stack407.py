import os
import unittest
from kitchen import parse
from dishes407 import pan,recipes,cases
from split40 import split
from suite40 import batch


class Syntax(unittest.TestCase):
    def test_bad_stack(self):
        for cmd in ('flip','restack','peel .5','layer 0 20 rice 100','under 5 25 rice',
                    'layer 4 20 unknown 200','layer 4 20 pork 120\npeel 2'):
            with self.assertRaises(ValueError):
                parse(pan+cmd)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Stack(unittest.TestCase):
    def test_interfaces(self):
        s=pan+'layer 3 20 egg 65\nlayer 7 20 rice 120\nfire 90 1100 0'
        tests=[s,s+'\nflip\nflip',s+'\npeel 1',s+'\npeel 1\nrestack\nfire 20 500 0',
               '\n'.join(split(s)),s+'\nfire 25 0 1']
        a,b,c,d,e,f=[g[-1] for g in batch([('','',t) for t in tests])]
        for x in (a,b,c,d,e,f):
            self.assertEqual(x['state']['mass_mg']+x['vapor_mg'],185000)
            self.assertLess(abs(x['pan']['residual_J']),.001)
        for x in (b,e):
            for k in ('links','meal','bite'):
                self.assertEqual(x[k],a[k])
        self.assertEqual(a['parts'][-1]['local']['area_m2s'],0)
        self.assertGreater(abs(a['links'][0]['heat_J']),0)
        self.assertGreater(a['links'][0]['bond'],.2)
        self.assertFalse(c['links'][0]['active'])
        self.assertFalse(f['links'][0]['active'])
        self.assertTrue(d['links'][-1]['active'])
        self.assertGreater(d['links'][-1]['bond'],0)
        self.assertEqual(c['meal']['food_mg'],a['meal']['food_mg'])

    def test_structural_names(self):
        tests=[x for x in cases() if x[1] in ('base','strong')]
        for (name,mode,_),steps in zip(tests,batch(tests),strict=True):
            result=steps[-1]
            self.assertEqual(result['title']==name+'風',mode=='base')
            self.assertEqual(result['meal']['endpoint'],'auto')
